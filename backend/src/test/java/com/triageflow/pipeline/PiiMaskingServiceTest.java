package com.triageflow.pipeline;

import com.triageflow.pipeline.PiiMaskingService.PiiMaskingResult;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PiiMaskingServiceTest {

    private final PiiMaskingService service = new PiiMaskingService();

    @Test
    void masksJwtBearerApiKeyCredentialsEmailAndIp() {
        String raw = """
                2026-12-06T10:00:00Z DEBUG Auth - ip=192.168.1.42 email=alice@example.com
                2026-12-06T10:00:01Z DEBUG Auth - Authorization: Bearer mySuperSecretToken987654
                2026-12-06T10:00:02Z DEBUG Auth - key=sk-live1234567890abcdef1234
                2026-12-06T10:00:03Z DEBUG Auth - jwt=eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0.dozjgNryP4J3jVmNHl0w5N_XgL0n3I9PlFUP0THsR8U
                2026-12-06T10:00:04Z WARN  Db - password=MyDbPass!99 phone=13800138000
                """;

        PiiMaskingResult res = service.maskText(raw);

        assertThat(res.maskedText())
                .contains("[REDACTED_IP]")
                .contains("[REDACTED_EMAIL]")
                .contains("[REDACTED_SECRET]")
                .contains("[REDACTED_JWT]")
                .contains("password=[REDACTED_CREDENTIAL]")
                .doesNotContain("192.168.1.42")
                .doesNotContain("alice@example.com")
                .doesNotContain("mySuperSecretToken987654")
                .doesNotContain("sk-live1234567890abcdef1234")
                .doesNotContain("eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9")
                .doesNotContain("MyDbPass!99")
                .doesNotContain("13800138000");

        assertThat(res.totalMaskedCount()).isGreaterThanOrEqualTo(7);
        assertThat(res.totalLines()).isEqualTo(5);
    }

    @Test
    void returnsZeroCountForCleanLog() {
        PiiMaskingResult res = service.maskText("2026-12-06T10:00:00Z INFO HealthCheck OK");
        assertThat(res.totalMaskedCount()).isZero();
        assertThat(res.maskedText()).isEqualTo("2026-12-06T10:00:00Z INFO HealthCheck OK");
    }
}
