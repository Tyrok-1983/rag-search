# Контрольные запросы и методика eval

Набор запросов прогоняется после каждого изменения пайплайна.
Метрики: recall@5 (доля запросов, где ожидаемый документ попал в первые 5 выдач)
и MRR (обратный ранг первого релевантного результата).

## Запросы

| № | Запрос | Ожидаемый документ |
|---|--------|--------------------|
| 1 | how does hybrid retrieval improve recall | hybrid-retrieval.pdf |
| 2 | embedding cache for repeated uploads | caching.md |
| 3 | what happens when the llm is down | degradation.md |
| 4 | vector similarity search in postgres | pgvector-notes.md |
| 5 | query rewriting with rrf fusion | rewrite-rrf.md |
| 6 | hnsw index cosine distance | pgvector-notes.md |
| 7 | chunking long documents | chunking.md |
| 8 | prometheus metrics for rag service | observability.md |
| 9 | upload limit validation errors | api-errors.md |
| 10 | resilience retries for model calls | resilience.md |

## Как прогонять

1. Загрузите фикстуры из `eval/fixtures/` (или свои документы с теми же темами).
2. Для каждого запроса вызовите `GET /api/search?query=...&topK=5`.
3. Отметьте наличие ожидаемого документа в выдаче и его позицию.
4. Сравните recall@5 и MRR с предыдущим прогоном; падение — сигнал регрессии.
