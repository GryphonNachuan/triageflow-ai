package com.triageflow.service;

import com.triageflow.model.vo.KbSearchResultVO;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class KbSearchService {

    public static final int DEFAULT_TOP_K = 3;
    public static final double DEFAULT_SIMILARITY_THRESHOLD = 0.55;

    private final VectorStore vectorStore;

    public List<KbSearchResultVO> search(String query) {
        return search(query, DEFAULT_TOP_K, DEFAULT_SIMILARITY_THRESHOLD);
    }

    public List<KbSearchResultVO> search(String query, int topK, double similarityThreshold) {
        if (query == null || query.isBlank()) {
            return List.of();
        }
        int safeTopK = Math.max(1, Math.min(topK, 10));
        double safeThreshold = Math.max(0.0, Math.min(similarityThreshold, 1.0));

        SearchRequest request = SearchRequest.builder()
                .query(query.trim())
                .topK(safeTopK)
                .similarityThreshold(safeThreshold)
                .build();

        List<Document> docs = vectorStore.similaritySearch(request);
        if (docs == null || docs.isEmpty()) {
            return List.of();
        }
        return docs.stream().map(this::toVO).toList();
    }

    private KbSearchResultVO toVO(Document doc) {
        Map<String, Object> meta = doc.getMetadata();
        Long docId = extractLong(meta.get("kb_doc_id"));
        String title = String.valueOf(meta.getOrDefault("title", "Untitled"));
        String category = String.valueOf(meta.getOrDefault("category", "General"));
        double score = doc.getScore() != null ? doc.getScore() : 0.0;
        return new KbSearchResultVO(docId, title, category, Math.round(score * 10000.0) / 10000.0, doc.getText());
    }

    private Long extractLong(Object val) {
        if (val instanceof Number n) {
            return n.longValue();
        }
        if (val instanceof String s && !s.isBlank()) {
            try {
                return Long.parseLong(s);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }
}
