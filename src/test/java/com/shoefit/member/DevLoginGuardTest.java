package com.shoefit.member;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** 개발용 가짜 로그인은 local 프로필 + 설정 둘 다 있어야만 열린다. 배포(기본 프로필)는 설정을 켜도 404. */
class DevLoginGuardTest {

    @Nested
    @SpringBootTest(properties = "shoefit.dev-login.enabled=true")
    @AutoConfigureMockMvc
    @DisplayName("기본 프로필")
    class DefaultProfile {
        @Autowired MockMvc mvc;

        @Test
        void 설정을_켜도_열리지_않는다() throws Exception {
            mvc.perform(get("/dev/login").param("nickname", "남의계정")).andExpect(status().isNotFound());
        }
    }

    @Nested
    @SpringBootTest(properties = "shoefit.dev-login.enabled=true")
    @ActiveProfiles("local")
    @AutoConfigureMockMvc
    @DisplayName("로컬 프로필")
    class LocalProfile {
        @Autowired MockMvc mvc;

        @Test
        void 로컬에서만_열린다() throws Exception {
            mvc.perform(get("/dev/login").param("nickname", "개발자"))
                    .andExpect(status().isFound())
                    .andExpect(redirectedUrl("/measure.html"));
        }
    }
}
