package com.example.ragsearch;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.ragsearch.service.Fusion;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;

class FusionTest {

    @Test
    void docPresentInBothListsRanksFirst() {
        Document shared = new Document("shared", Map.of("document_id", "doc-1"));
        Document onlyFirst = new Document("only-first", Map.of());
        Document onlySecond = new Document("only-second", Map.of());
        List<Document> merged = Fusion.rrf(List.of(shared, onlyFirst), List.of(shared, onlySecond), 3);
        assertThat(merged.get(0).getText()).isEqualTo("shared");
        assertThat(merged).hasSize(3);
    }

    @Test
    void limitTruncatesResults() {
        List<Document> first = List.of(new Document("a"), new Document("b"), new Document("c"));
        List<Document> merged = Fusion.rrf(first, List.of(), 2);
        assertThat(merged).hasSize(2);
        assertThat(merged.get(0).getText()).isEqualTo("a");
    }

    @Test
    void emptyInputsProduceEmptyOutput() {
        assertThat(Fusion.rrf(List.of(), List.of(), 5)).isEmpty();
    }
}
