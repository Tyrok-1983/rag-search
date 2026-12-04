package com.example.ragsearch.service;

import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** Общий кэш эмбеддингов в PostgreSQL: одинаков для всех инстансов приложения. */
@Service
public class EmbeddingCacheService {

    private final JdbcTemplate jdbcTemplate;

    public EmbeddingCacheService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Optional<float[]> get(String documentId, String chunkHash) {
        List<String> found = jdbcTemplate.queryForList(
            "SELECT embedding::text FROM rag_embedding_cache WHERE document_id = ? AND chunk_hash = ?",
            String.class, documentId, chunkHash);
        if (found.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(parseVector(found.get(0)));
    }

    public void put(String documentId, String chunkHash, float[] embedding) {
        jdbcTemplate.update(
            "INSERT INTO rag_embedding_cache (document_id, chunk_hash, embedding) VALUES (?, ?, ?::vector) "
                + "ON CONFLICT (document_id, chunk_hash) DO UPDATE SET embedding = EXCLUDED.embedding",
            documentId, chunkHash, toVectorLiteral(embedding));
    }

    public static float[] parseVector(String pgLiteral) {
        String body = pgLiteral.replace("[", "").replace("]", "");
        if (body.isBlank()) {
            return new float[0];
        }
        String[] parts = body.split(",");
        float[] out = new float[parts.length];
        for (int i = 0; i < parts.length; i++) {
            out[i] = Float.parseFloat(parts[i].trim());
        }
        return out;
    }

    public static String toVectorLiteral(float[] vector) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < vector.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(vector[i]);
        }
        return sb.append(']').toString();
    }
}
