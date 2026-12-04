package com.example.ragsearch.config;

import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** Создаёт таблицу кэша эмбеддингов и HNSW-индекс после готовности векторного стора. */
@Component
public class SchemaInitializer {

    private static final Logger log = LoggerFactory.getLogger(SchemaInitializer.class);

    private final JdbcTemplate jdbcTemplate;
    private final String tableName;

    public SchemaInitializer(JdbcTemplate jdbcTemplate,
                             @Value("${rag.table-name:rag_chunks}") String tableName) {
        this.jdbcTemplate = jdbcTemplate;
        this.tableName = tableName;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void initialize() {
        try {
            jdbcTemplate.execute("CREATE TABLE IF NOT EXISTS rag_embedding_cache ("
                + "document_id VARCHAR(255) NOT NULL, "
                + "chunk_hash VARCHAR(64) NOT NULL, "
                + "embedding vector NOT NULL, "
                + "PRIMARY KEY (document_id, chunk_hash))");
            jdbcTemplate.execute("CREATE INDEX IF NOT EXISTS " + tableName + "_hnsw_idx ON "
                + tableName + " USING hnsw (embedding vector_cosine_ops)");
            log.info("schema initialized: cache table and HNSW index ready");
        } catch (Exception e) {
            log.warn("schema initialization skipped: {}", e.getMessage(), Map.of("reason", "schema"));
        }
    }
}
