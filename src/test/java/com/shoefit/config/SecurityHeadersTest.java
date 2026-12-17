package com.shoefit.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class SecurityHeadersTest {

    @Autowired MockMvc mvc;

    // src 없는 <script> 와 onclick= 같은 이벤트 속성. CSP script-src 'self' 에서 막혀 화면이 깨진다.
    static final Pattern INLINE_SCRIPT = Pattern.compile("<script(?![^>]*\\bsrc=)[^>]*>", Pattern.CASE_INSENSITIVE);
    static final Pattern INLINE_HANDLER = Pattern.compile("\\son[a-z]+\\s*=", Pattern.CASE_INSENSITIVE);

    @Test
    void 화면이_열리고_CSP와_Referrer_Policy가_붙고_인라인_스크립트가_없다() throws Exception {
        for (String page : new String[]{"/index.html", "/measure.html", "/result.html", "/pay-success.html"}) {
            String html = mvc.perform(get(page))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Content-Security-Policy", containsString("script-src 'self' https://js.tosspayments.com")))
                    .andExpect(header().string("Content-Security-Policy", containsString("object-src 'none'")))
                    .andExpect(header().string("Content-Security-Policy", containsString("frame-ancestors 'none'")))
                    .andExpect(header().string("Referrer-Policy", "strict-origin-when-cross-origin"))
                    .andReturn().getResponse().getContentAsString();
            assertThat(INLINE_SCRIPT.matcher(html).find()).as(page + " 인라인 스크립트").isFalse();
            assertThat(INLINE_HANDLER.matcher(html).find()).as(page + " 이벤트 속성").isFalse();
        }
        for (String js : new String[]{"/index.js", "/measure.js", "/result.js", "/pay-success.js"}) {
            mvc.perform(get(js)).andExpect(status().isOk());
        }
    }

    @Test
    void API_응답에도_보안_헤더가_붙는다() throws Exception {
        mvc.perform(get("/api/shoe-models"))
                .andExpect(header().exists("Content-Security-Policy"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"));
    }
}
