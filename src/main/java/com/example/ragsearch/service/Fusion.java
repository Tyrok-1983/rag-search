package com.example.ragsearch.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.ai.document.Document;

/** Слияние двух выдач по Reciprocal Rank Fusion. */
public final class Fusion {

    private static final int RRF_K = 60;

    private Fusion() {
    }

    public static List<Document> rrf(List<Document> first, List<Document> second, int limit) {
        Map<String, Double> scores = new LinkedHashMap<>();
        Map<String, Document> byContent = new LinkedHashMap<>();
        accumulate(first, scores, byContent);
        accumulate(second, scores, byContent);
        List<Map.Entry<String, Double>> ranked = new ArrayList<>(scores.entrySet());
        ranked.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));
        List<Document> out = new ArrayList<>();
        for (Map.Entry<String, Double> entry : ranked) {
            if (out.size() >= limit) {
                break;
            }
            out.add(byContent.get(entry.getKey()));
        }
        return out;
    }

    private static void accumulate(List<Document> docs, Map<String, Double> scores,
                                   Map<String, Document> byContent) {
        for (int i = 0; i < docs.size(); i++) {
            Document doc = docs.get(i);
            scores.merge(doc.getText(), 1.0 / (RRF_K + i + 1), Double::sum);
            byContent.putIfAbsent(doc.getText(), doc);
        }
    }
}
