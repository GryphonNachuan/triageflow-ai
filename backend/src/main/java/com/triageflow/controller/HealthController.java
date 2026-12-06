package com.triageflow.controller;

import com.triageflow.common.ApiResponse;
import com.triageflow.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/health")
@RequiredArgsConstructor
public class HealthController {

    private final SysUserMapper sysUserMapper;
    private final JdbcTemplate jdbcTemplate;
    private final ChatClient chatClient;
    private final EmbeddingModel embeddingModel;

    /**
     * Phase 1 connectivity check: Spring Boot + MyBatis-Plus + PostgreSQL 16 + pgvector.
     */
    @GetMapping
    public ApiResponse<Map<String, Object>> health() {
        Long userCount = sysUserMapper.selectCount(null);
        String pgvectorVersion = jdbcTemplate.queryForObject(
                "SELECT extversion FROM pg_extension WHERE extname = 'vector'",
                String.class
        );

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("status", "UP");
        data.put("database", "PostgreSQL connected");
        data.put("pgvectorVersion", pgvectorVersion);
        data.put("sysUserCount", userCount);
        return ApiResponse.ok(data);
    }

    /**
     * Phase 1 connectivity check: Spring AI + SiliconFlow (Chat + 1024-dim Embedding).
     */
    @GetMapping("/ai")
    public ApiResponse<Map<String, Object>> aiHealth() {
        String chatReply = chatClient.prompt()
                .user("Reply with exactly: OK")
                .call()
                .content();

        float[] embedding = embeddingModel.embed("TriageFlow AI connectivity check");

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("status", "UP");
        data.put("chatReply", chatReply != null ? chatReply.trim() : "");
        data.put("embeddingDimensions", embedding.length);
        data.put("expectedDimensions", 1024);
        data.put("dimensionsMatched", embedding.length == 1024);
        return ApiResponse.ok(data);
    }
}
