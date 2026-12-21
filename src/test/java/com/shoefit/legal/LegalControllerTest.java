package com.shoefit.legal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

/** 개인정보 처리방침과 안드로이드 앱 확인 파일은 로그인 없이 열린다. */
@SpringBootTest(properties = {
        "shoefit.contact=privacy@example.com",
        "shoefit.android.package-name=com.happyzerojun.shoefit",
        "shoefit.android.cert-sha256=AA:BB, CC:DD"})
@AutoConfigureMockMvc
class LegalControllerTest {
    @Autowired MockMvc mvc;

    @Test void 처리방침_화면이_로그인_없이_열리고_인라인_스크립트가_없다() throws Exception {
        // 정적 파일 응답에는 문자셋이 없어 MockMvc가 ISO-8859-1로 읽으므로 UTF-8로 직접 푼다.
        String html = new String(mvc.perform(get("/privacy.html"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
        assertThat(html).contains("개인정보 처리방침", "7일 뒤 자동으로 지웁니다");
        assertThat(html).doesNotContainPattern("<script(?![^>]*\\bsrc=)[^>]*>");
        mvc.perform(get("/privacy.js")).andExpect(status().isOk());
    }

    @Test void 첫_화면에서_처리방침으로_갈_수_있다() throws Exception {
        mvc.perform(get("/index.html"))
                .andExpect(content().string(containsString("href=\"/privacy.html\"")));
    }

    @Test void 문의_메일을_돌려준다() throws Exception {
        mvc.perform(get("/legal/contact"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("privacy@example.com"));
    }

    @Test void 앱_확인_파일에_패키지와_지문이_있다() throws Exception {
        mvc.perform(get("/.well-known/assetlinks.json"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("application/json"))
                .andExpect(jsonPath("$[0].relation[0]").value("delegate_permission/common.handle_all_urls"))
                .andExpect(jsonPath("$[0].target.package_name").value("com.happyzerojun.shoefit"))
                .andExpect(jsonPath("$[0].target.sha256_cert_fingerprints[0]").value("AA:BB"))
                .andExpect(jsonPath("$[0].target.sha256_cert_fingerprints[1]").value("CC:DD"));
    }
}
