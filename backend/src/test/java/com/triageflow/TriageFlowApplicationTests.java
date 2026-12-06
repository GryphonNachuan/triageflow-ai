package com.triageflow;

import com.triageflow.common.ApiResponse;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TriageFlowApplicationTests {

    @Test
    void apiResponseOkWrapsData() {
        ApiResponse<String> response = ApiResponse.ok("pong");
        assertThat(response.code()).isEqualTo(200);
        assertThat(response.message()).isEqualTo("ok");
        assertThat(response.data()).isEqualTo("pong");
    }

    @Test
    void apiResponseErrorSetsCodeAndMessage() {
        ApiResponse<Void> response = ApiResponse.error(400, "invalid request");
        assertThat(response.code()).isEqualTo(400);
        assertThat(response.message()).isEqualTo("invalid request");
        assertThat(response.data()).isNull();
    }
}
