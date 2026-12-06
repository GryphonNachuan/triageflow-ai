package com.triageflow.config;

import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceTest {

    @Test
    void generatesAndParsesJwtWithRoleAndDisplayName() {
        JwtService jwtService = new JwtService("test-secret-key-for-triageflow-ai");
        String token = jwtService.generateToken("admin", "ADMIN", "Demo Admin");

        Claims claims = jwtService.parseToken(token);
        assertThat(claims.getSubject()).isEqualTo("admin");
        assertThat(claims.get("role", String.class)).isEqualTo("ADMIN");
        assertThat(claims.get("displayName", String.class)).isEqualTo("Demo Admin");
    }
}
