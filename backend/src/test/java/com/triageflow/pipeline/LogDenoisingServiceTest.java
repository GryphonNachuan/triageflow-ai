package com.triageflow.pipeline;

import com.triageflow.pipeline.LogDenoisingService.LogDenoisingResult;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LogDenoisingServiceTest {

    private final LogDenoisingService service = new LogDenoisingService();

    @Test
    void filtersNoiseAndExtractsTraceIdsAndStatuses() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 30; i++) {
            sb.append("2026-12-06T10:00:").append(String.format("%02d", i)).append("Z DEBUG Heartbeat - ok\n");
        }
        sb.append("2026-12-06T10:01:05Z ERROR NginxIngress - upstream timed out status=504 X-Request-ID=req_test_9911\n");
        sb.append("2026-12-06T10:01:06Z WARN  HikariPool - pool exhausted trace_id=tr_pool_7722\n");
        for (int i = 0; i < 30; i++) {
            sb.append("2026-12-06T10:02:").append(String.format("%02d", i)).append("Z INFO Metrics - flushed\n");
        }

        LogDenoisingResult res = service.denoise(sb.toString());

        assertThat(res.originalLineCount()).isEqualTo(62);
        assertThat(res.retainedLineCount()).isLessThan(20);
        assertThat(res.traceIds()).contains("req_test_9911", "tr_pool_7722");
        assertThat(res.httpStatuses()).contains("504");
        assertThat(res.timeWindow()).contains("2026-12-06T10:01:05Z");
        assertThat(res.denoisedLog()).contains("upstream timed out");
    }

    @Test
    void capsOutputAtSixThousandChars() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 300; i++) {
            sb.append("2026-12-06T10:00:00Z ERROR UniqueFailure #").append(i)
                    .append(" - Detailed stack trace payload segment ").append("X".repeat(80)).append("\n");
        }

        LogDenoisingResult res = service.denoise(sb.toString());
        assertThat(res.denoisedLog().length()).isLessThanOrEqualTo(LogDenoisingService.MAX_OUTPUT_CHARS);
    }
}
