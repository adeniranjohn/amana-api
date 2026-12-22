package com.amana.api.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Test;

class DatabaseUrlEnvironmentTest {

    @Test
    void herokuUrlBecomesJdbcWithSsl() {
        Map<String, Object> p = DatabaseUrlEnvironment.fromUri("postgres://u1:p%40ss@ec2-1-2-3-4.compute-1.amazonaws.com:5432/d9abc");
        assertThat(p).containsEntry("spring.datasource.url",
                        "jdbc:postgresql://ec2-1-2-3-4.compute-1.amazonaws.com:5432/d9abc?sslmode=require")
                .containsEntry("spring.datasource.username", "u1")
                .containsEntry("spring.datasource.password", "p@ss");
    }

    @Test
    void localUrlNeedsNoSslAndDefaultPort() {
        assertThat(DatabaseUrlEnvironment.fromUri("postgresql://postgres:pw@localhost/amana"))
                .containsEntry("spring.datasource.url", "jdbc:postgresql://localhost:5432/amana");
    }

    @Test
    void keepsAnSslModeThatIsGiven() {
        assertThat(DatabaseUrlEnvironment.fromUri("postgres://u:p@db.example.com:6543/x?sslmode=verify-full"))
                .containsEntry("spring.datasource.url", "jdbc:postgresql://db.example.com:6543/x?sslmode=verify-full");
    }

    @Test
    void jdbcUrlIsLeftAlone() {
        assertThat(DatabaseUrlEnvironment.fromUri("jdbc:postgresql://localhost:5432/amana")).isEmpty();
        assertThat(DatabaseUrlEnvironment.fromUri(null)).isEmpty();
    }
}
