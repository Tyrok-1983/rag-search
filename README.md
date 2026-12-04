# RAG Search (Spring Boot 3.5 + Spring AI + pgvector)

Локальный RAG-поиск по документам: загрузка (PDF/DOCX/TXT через Apache Tika),
чанкование, эмбеддинги Ollama (nomic-embed-text, 768 измерений), векторный поиск
pgvector (HNSW, COSINE_DISTANCE) плюс перефразирование запроса LLM и слияние RRF.
При недоступности LLM — graceful degradation до чисто векторного поиска со счётчиком метрики.

## Архитектура

```
POST /api/documents/upload
   → Tika (текст) → TokenTextSplitter (чанки)
   → кэш эмбеддингов (pg, ключ document_id + sha256)  ← попадание: вставка без пересчёта
   → промах: EmbeddingModel (Ollama, ретрай Resilience4j) → VectorStore.add (pgvector)

POST /api/search (JSON-тело: query, topK)
   → векторный поиск (HNSW, COSINE_DISTANCE)
   → query rewriting через LLM (ретрай + таймаут; отказ → деградация + метрика)
   → слияние двух выдач по RRF → ответ
```

## Быстрый старт (нужен только Docker)

```bash
docker compose up -d --build
# swagger:   http://localhost:8080/swagger-ui.html
# метрики:   http://localhost:8080/actuator/prometheus
```

Модель эмбеддингов подтягивается автоматически; для перефразирования скачайте LLM:

```bash
docker compose exec ollama ollama pull nomic-embed-text
docker compose exec ollama ollama pull llama3.2
```

Без LLM сервис полностью работоспособен — только с пометкой degraded в выдаче.

## API

- `POST /api/documents/upload` (multipart: file, documentId) → `{chunksIndexed, chunksReused}`
- `POST /api/search` (JSON-тело: `{query, topK?}`) → `{hits[], degraded, rewrittenQuery}` —
  текст запроса идёт в теле, чтобы не попадать в access-логи и прокси в открытом виде
- `DELETE /api/documents/{documentId}` → 204

Ошибки — единый конверт `ApiError` (timestamp/path/code/message/details):
400 VALIDATION_ERROR, 413 DOCUMENT_TOO_LARGE, 422 DOCUMENT_NOT_READABLE,
503 STORAGE_UNAVAILABLE, 500 INTERNAL_ERROR (без утечки деталей).

## Метрики

- `rag_rewrites_degraded_total` — сколько запросов прошло без LLM (деградация)
- `rag_search_time_seconds`, `rag_index_time_seconds` — таймеры с гистограммами
- `rag_index_chunks_reused_total` / `rag_index_chunks_computed_total` — попадания кэша
- traceId-корреляция в логах (micrometer-tracing, brave-мост); JSON-логи в docker-профиле

## Конфигурация

Всё через `application.yml` + env: `DB_HOST`, `OLLAMA_BASE_URL`, `EMBEDDING_MODEL`,
`LLM_MODEL`, `RAG_MAX_UPLOAD_MB`, `RAG_LLM_TIMEOUT_MS`, `RAG_SEARCH_TOP_K`, `RAG_TABLE_NAME`,
`EMBEDDING_DIMENSIONS`. Типизированные свойства `rag.*` (record `RagProperties`)
валидируются при старте.

## Тесты

- Юнит: `mvn test` — чанкование и кэш, RRF-слияние, деградация и таймаут LLM, конверт ошибок, валидация конфигурации.
- Интеграционные (нужен Docker): `docker compose -f docker-compose.test.yml run --rm it` —
  полный цикл «загрузка → поиск», переиспользование кэша, деградация при мёртвой LLM.
  Testcontainers поднимает реальный PostgreSQL с pgvector; эмбеддинги — детерминированная
  bag-of-words заглушка, весь цикл офлайн, без весов моделей.

## Масштабирование

См. [README-scale.md](README-scale.md): по умолчанию ровно 1 реплика; вторая — вручную
через overlay `docker-compose.scale.yml` и `--scale app=2`, либо через опциональный
`autoscale.sh` (гистерезис 3/10, потолок 4).

## Трейд-оффы (осознанные)

- Схема через `initialize-schema` + `SchemaInitializer`, без Flyway — для демо; для прода добавить миграции.
- Нет Maven Wrapper — Maven живёт в build-образе Dockerfile.
- Ollama — одна нода инференса; при нескольких репликах приложения масштабируйте его отдельно.
- pgvector/HNSW — один узел PostgreSQL; до миллионов векторов работает хорошо, дальше — партиционирование.

## Eval

[eval/queries.md](eval/queries.md) — контрольные запросы и методика recall@5 / MRR.
