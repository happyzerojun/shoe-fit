package com.shoefit.config;

import static org.assertj.core.api.Assertions.assertThat;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import java.io.IOException;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * 운영 DB(Neon Postgres)와 같은 종류의 진짜 Postgres 를 띄워서,
 * db/postgresql 마이그레이션이 끝까지 돌고 엔티티 검증(ddl-auto=validate)을 통과하는지 본다.
 * 이게 깨진 채로 배포되면 서버가 아예 뜨지 않는다.
 */
@SpringBootTest
class PostgresMigrationTest {

    static final EmbeddedPostgres PG;

    static {
        try {
            PG = EmbeddedPostgres.start();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", () -> PG.getJdbcUrl("postgres", "postgres"));
        r.add("spring.datasource.username", () -> "postgres");
        r.add("spring.datasource.password", () -> "postgres");
        r.add("spring.flyway.locations", () -> "classpath:db/postgresql");
    }

    @AfterAll
    static void stop() throws IOException {
        PG.close();
    }

    @Autowired JdbcTemplate jdbc;

    @Test
    void 마이그레이션이_끝까지_돌고_신발_목록이_들어간다() {
        Integer versions = jdbc.queryForObject(
                "select count(*) from flyway_schema_history where success", Integer.class);
        assertThat(versions).isEqualTo(5);
        Integer shoes = jdbc.queryForObject("select count(*) from shoe_model", Integer.class);
        assertThat(shoes).isEqualTo(54);
        Integer active = jdbc.queryForObject("select count(*) from shoe_model where active", Integer.class);
        assertThat(active).isEqualTo(28);
    }

    @Test
    void 아이디는_DB가_매긴다() {
        Long id = jdbc.queryForObject(
                "insert into member (kakao_id, nickname, created_at) values ('pg-test', '테스트', now()) returning id",
                Long.class);
        assertThat(id).isPositive();
    }
}
