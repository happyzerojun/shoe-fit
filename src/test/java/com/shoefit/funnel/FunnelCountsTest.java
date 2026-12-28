package com.shoefit.funnel;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shoefit.funnel.FunnelCounts.Step;
import com.shoefit.measurement.FootMeasurerTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 날짜와 들어온 곳별 합계만 남고, 한 사람이 여러 번 눌러도 한 번이며, 체험 기록을 지워도 숫자는 남는다. */
@SpringBootTest(properties = {
        "shoefit.guest-login.enabled=true",
        "shoefit.beta.all-free=true",
        "spring.datasource.url=jdbc:h2:mem:funneltest;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1"})
@AutoConfigureMockMvc
class FunnelCountsTest {

    static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0x10, 'J', 'F', 'I', 'F', 0, 1};
    // 한국 시각 2026-12-29 23:59. UTC 로는 아직 14:59 라 날짜를 한국 기준으로 세는지 드러난다.
    static final Clock KST = Clock.fixed(Instant.parse("2026-12-29T14:59:00Z"), ZoneId.of("Asia/Seoul"));

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired FunnelCounts bean;

    @BeforeEach
    @AfterEach
    void clean() {
        bean.flush();
        jdbc.update("delete from funnel_count");
    }

    List<String> rows(boolean withDay) {
        return jdbc.query("select counted_on, channel, step, total from funnel_count order by counted_on, channel, step",
                (r, i) -> (withDay ? r.getString(1) + " " : "") + r.getString(2) + " " + r.getString(3) + " " + r.getLong(4));
    }

    @Test
    void 체험부터_구매처_버튼까지_한_사람은_단계마다_한_번만_센다() throws Exception {
        mvc.perform(get("/api/ping")).andExpect(status().isOk());                       // 깨우기만 한 요청은 세지 않는다
        mvc.perform(get("/api/ping?visit=true&from=insta")).andExpect(status().isOk());
        MockHttpSession session = (MockHttpSession) mvc.perform(get("/guest/login?from=insta").with(r -> { r.setRemoteAddr("10.9.0.1"); return r; }))
                .andExpect(status().isFound()).andReturn().getRequest().getSession();
        long measurementId = measure(session);
        measure(session);                                                              // 다시 재도 한 번
        JsonNode items = json.readTree(mvc.perform(get("/api/measurements/" + measurementId + "/recommendations").session(session))
                .andReturn().getResponse().getContentAsString()).get("items");
        for (int i = 0; i < 3; i++) {                                                  // 여러 신발을 눌러도 한 번
            mvc.perform(get(items.get(i).get("buyUrl").asText()).session(session)).andExpect(status().isFound());
        }
        assertThat(rows(false)).isEmpty();                                             // 모았다가 쓴다
        bean.flush();
        assertThat(rows(false)).containsExactly("insta BUY 1", "insta RESULT 1", "insta START 1", "insta VISIT 1");
    }

    @Test
    void 열리지_않은_구매_링크는_세지_않는다() throws Exception {
        MockHttpSession session = (MockHttpSession) mvc.perform(get("/guest/login").with(r -> { r.setRemoteAddr("10.9.0.2"); return r; }))
                .andExpect(status().isFound()).andReturn().getRequest().getSession();
        mvc.perform(get("/r/999999").session(session)).andExpect(status().isNotFound());
        bean.flush();
        assertThat(rows(false)).containsExactly("none START 1");
    }

    @Test
    void 한국_날짜로_세고_모르는_이름은_other로_합친다() {
        FunnelCounts c = new FunnelCounts(jdbc, KST, true);
        for (String from : new String[]{null, " ", "nope", "INSTA", "'; drop table member;--", "x".repeat(500)}) c.visit(from);
        c.flush();
        c.flush();   // 쓸 것이 없으면 그대로
        assertThat(rows(true)).containsExactly("2026-12-29 none VISIT 2", "2026-12-29 other VISIT 4");
    }

    @Test
    void 서버_여러_대가_동시에_써도_합계가_맞다() throws Exception {
        int servers = 4, each = 25;
        ExecutorService pool = Executors.newFixedThreadPool(servers);
        CountDownLatch go = new CountDownLatch(1);
        for (int s = 0; s < servers; s++) {
            FunnelCounts c = new FunnelCounts(jdbc, KST, true);
            pool.submit(() -> {
                go.await();
                for (int i = 0; i < each; i++) { c.visit("okky"); c.flush(); }
                for (int i = 0; i < 5; i++) c.flush();   // 잠금에 걸려 미뤄진 것까지 쓴다
                return null;
            });
        }
        go.countDown();
        pool.shutdown();
        assertThat(pool.awaitTermination(30, TimeUnit.SECONDS)).isTrue();
        assertThat(rows(true)).containsExactly("2026-12-29 okky VISIT " + servers * each);
    }

    @Test
    void DB가_막히면_버리지_않고_다음에_쓴다() {
        JdbcTemplate flaky = mock(JdbcTemplate.class);
        when(flaky.update(anyString(), any(Object[].class)))
                .thenThrow(new DataAccessResourceFailureException("down"))
                .thenAnswer(i -> jdbc.update(i.getArgument(0, String.class), java.util.Arrays.copyOfRange(i.getArguments(), 1, i.getArguments().length)));
        FunnelCounts c = new FunnelCounts(flaky, KST, true);
        c.visit("okky");
        c.flush();
        assertThat(rows(true)).isEmpty();
        c.flush();
        assertThat(rows(true)).containsExactly("2026-12-29 okky VISIT 1");
    }

    private long measure(MockHttpSession session) throws Exception {
        String[] keys = new String[2];
        for (int i = 0; i < 2; i++) {
            keys[i] = json.readTree(mvc.perform(multipart("/api/photos").file(new MockMultipartFile("file", "f.jpg", "image/jpeg", JPEG))
                    .session(session).with(csrf())).andReturn().getResponse().getContentAsString()).get("photoKey").asText();
        }
        Map<String, Object> req = Map.of("leftPhotoKey", keys[0], "rightPhotoKey", keys[1],
                "left", FootMeasurerTest.footOnPaper(262, 100, 0), "right", FootMeasurerTest.footOnPaper(264, 101, 0),
                "archType", "UNKNOWN", "survey", Map.of("shoeType", "RUNNING", "usualSize", 265));
        return json.readTree(mvc.perform(post("/api/measurements").session(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(req)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("id").asLong();
    }
}
