package com.shoefit.legal;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

/** 환경 변수가 없으면 앱 확인 파일은 빈 배열, 문의 메일은 빈 문자열이다. */
@SpringBootTest
@AutoConfigureMockMvc
class AssetLinksEmptyTest {
    @Autowired MockMvc mvc;

    @Test void 값이_없으면_빈_배열과_빈_메일() throws Exception {
        mvc.perform(get("/.well-known/assetlinks.json")).andExpect(status().isOk()).andExpect(content().json("[]"));
        mvc.perform(get("/legal/contact")).andExpect(status().isOk()).andExpect(jsonPath("$.email").value(""));
    }
}
