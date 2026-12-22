package com.shoefit.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** 홈 화면에 추가 안내: 로그인 없이 열리고, 화면을 열 때 영상을 미리 부르지 않는다. */
@SpringBootTest
@AutoConfigureMockMvc
class InstallGuideTest {

    @Autowired MockMvc mvc;

    @Test
    void 기종별_영상을_조각으로_받을_수_있다() throws Exception {
        for (String kind : List.of("iphone27", "iphone26", "iphone-share", "android-chrome", "android-samsung")) {
            String path = "/guide/" + kind + ".mp4";
            assertThat(new ClassPathResource("static" + path).contentLength()).as(path).isBetween(10_000L, 400_000L);
            // 아이폰 사파리는 영상을 조각으로 요청한다. 206으로 답하지 않으면 재생하지 못한다.
            mvc.perform(get(path).header("Range", "bytes=0-1"))
                    .andExpect(status().isPartialContent())
                    .andExpect(header().string("Content-Type", "video/mp4"))
                    .andExpect(header().string("Content-Range", containsString("bytes 0-1/")));
        }
    }

    @Test
    void 화면에는_버튼만_있고_영상은_누를_때_받는다() throws Exception {
        for (String page : List.of("/index.html", "/result.html")) {
            String html = mvc.perform(get(page)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
            assertThat(html).as(page).contains("data-install-guide").contains("/install-hint.js")
                    .doesNotContain(".mp4").doesNotContain("install-guide.js");
        }
        for (String js : List.of("/install-hint.js", "/install-guide.js")) mvc.perform(get(js)).andExpect(status().isOk());
    }
}
