package com.example.ragsearch.it;

import org.testcontainers.containers.PostgreSQLContainer;

/** Единственный контейнер PostgreSQL на весь набор интеграционных тестов. */
public final class SharedPgVector {

    public static final PostgreSQLContainer<?> POSTGRES =
        new PostgreSQLContainer<>("pgvector/pgvector:pg16")
            .withDatabaseName("ragdb")
            .withUsername("rag")
            .withPassword("rag");

    private SharedPgVector() {
    }

    static {
        POSTGRES.start();
    }
}
