package com.triageflow.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.triageflow.mapper.KbDocumentMapper;
import com.triageflow.model.dto.KbDocumentRequest;
import com.triageflow.model.entity.KbDocument;
import com.triageflow.pipeline.MarkdownChunker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class KbDocumentService {

    private final KbDocumentMapper kbDocumentMapper;
    private final MarkdownChunker markdownChunker;
    private final VectorStore vectorStore;
    private final JdbcTemplate jdbcTemplate;

    public Page<KbDocument> listDocuments(String category, String keyword, int page, int size) {
        int safePage = Math.max(1, page);
        int safeSize = Math.max(1, Math.min(size, 50));

        LambdaQueryWrapper<KbDocument> wrapper = new LambdaQueryWrapper<>();
        if (category != null && !category.isBlank()) {
            wrapper.eq(KbDocument::getCategory, category.trim());
        }
        if (keyword != null && !keyword.isBlank()) {
            String kw = keyword.trim();
            wrapper.and(w -> w.like(KbDocument::getTitle, kw)
                    .or().like(KbDocument::getTags, kw)
                    .or().like(KbDocument::getContentMd, kw));
        }
        wrapper.orderByDesc(KbDocument::getUpdatedAt, KbDocument::getId);
        return kbDocumentMapper.selectPage(new Page<>(safePage, safeSize), wrapper);
    }

    public KbDocument getDocument(Long id) {
        KbDocument doc = kbDocumentMapper.selectById(id);
        if (doc == null) {
            throw new IllegalArgumentException("Knowledge base document not found: id=" + id);
        }
        return doc;
    }

    @Transactional
    public KbDocument createDocument(String title, String category, String tags, String contentMd,
                                     Long sourceTicketId, String createdBy) {
        OffsetDateTime now = OffsetDateTime.now();
        KbDocument entity = new KbDocument();
        entity.setTitle(title.trim());
        entity.setCategory(category.trim());
        entity.setTags(tags != null ? tags.trim() : "");
        entity.setContentMd(contentMd);
        entity.setChunkCount(0);
        entity.setSourceTicketId(sourceTicketId);
        entity.setCreatedBy(createdBy != null ? createdBy : "admin");
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);

        kbDocumentMapper.insert(entity);

        int chunks = indexChunks(entity);
        entity.setChunkCount(chunks);
        kbDocumentMapper.updateById(entity);
        return entity;
    }

    @Transactional
    public KbDocument updateDocument(Long id, KbDocumentRequest req) {
        KbDocument existing = getDocument(id);
        existing.setTitle(req.title().trim());
        existing.setCategory(req.category().trim());
        existing.setTags(req.tags() != null ? req.tags().trim() : "");
        existing.setContentMd(req.contentMd());
        existing.setUpdatedAt(OffsetDateTime.now());

        deleteVectorsByDocId(id);
        int chunks = indexChunks(existing);
        existing.setChunkCount(chunks);
        kbDocumentMapper.updateById(existing);
        return existing;
    }

    @Transactional
    public void deleteDocument(Long id) {
        getDocument(id);
        int deletedVectors = deleteVectorsByDocId(id);
        kbDocumentMapper.deleteById(id);
        log.info("Deleted kb_document id={} and cascaded {} vector_store chunks", id, deletedVectors);
    }

    @Transactional
    public KbDocument reindexDocument(Long id) {
        KbDocument existing = getDocument(id);
        deleteVectorsByDocId(id);
        int chunks = indexChunks(existing);
        existing.setChunkCount(chunks);
        existing.setUpdatedAt(OffsetDateTime.now());
        kbDocumentMapper.updateById(existing);
        return existing;
    }

    public boolean existsByTitle(String title) {
        return kbDocumentMapper.selectCount(
                new LambdaQueryWrapper<KbDocument>().eq(KbDocument::getTitle, title)
        ) > 0;
    }

    private int indexChunks(KbDocument entity) {
        List<String> chunks = markdownChunker.chunk(entity.getContentMd());
        if (chunks.isEmpty()) {
            return 0;
        }
        List<Document> aiDocs = new ArrayList<>(chunks.size());
        for (int i = 0; i < chunks.size(); i++) {
            Map<String, Object> metadata = new HashMap<>();
            metadata.put("kb_doc_id", entity.getId());
            metadata.put("title", entity.getTitle());
            metadata.put("category", entity.getCategory());
            metadata.put("chunk_index", i);
            aiDocs.add(new Document(chunks.get(i), metadata));
        }
        vectorStore.add(aiDocs);
        log.info("Indexed {} chunks into vector_store for kb_document id={} ({})", chunks.size(), entity.getId(), entity.getTitle());
        return chunks.size();
    }

    private int deleteVectorsByDocId(Long docId) {
        return jdbcTemplate.update(
                "DELETE FROM vector_store WHERE (metadata->>'kb_doc_id')::bigint = ?",
                docId
        );
    }
}
