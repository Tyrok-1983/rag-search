package com.example.ragsearch.it;

import java.util.ArrayList;
import java.util.List;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * Детерминированная заглушка эмбеддингов: bag-of-words в 768 измерений.
 * Общие токены дают совпадающие компоненты, поэтому косинусная близость
 * имеет смысл даже без весов модели, весь цикл работает офлайн.
 */
@TestConfiguration
public class StubEmbeddingConfig {

    private static final int DIMENSIONS = 768;

    @Bean
    public EmbeddingModel stubEmbeddingModel() {
        return new EmbeddingModel() {
            @Override
            public EmbeddingResponse call(EmbeddingRequest request) {
                List<Embedding> embeddings = new ArrayList<>();
                List<String> instructions = request.getInstructions();
                for (int i = 0; i < instructions.size(); i++) {
                    embeddings.add(new Embedding(vector(instructions.get(i)), i));
                }
                return new EmbeddingResponse(embeddings);
            }

            @Override
            public float[] embed(Document document) {
                return vector(document.getText());
            }
        };
    }

    static float[] vector(String text) {
        float[] out = new float[DIMENSIONS];
        for (String token : text.toLowerCase().split("\\W+")) {
            if (!token.isEmpty()) {
                out[Math.floorMod(token.hashCode(), DIMENSIONS)] += 1.0f;
            }
        }
        double norm = 0.0;
        for (float v : out) {
            norm += (double) v * v;
        }
        double scale = norm > 0 ? Math.sqrt(norm) : 1.0;
        for (int i = 0; i < out.length; i++) {
            out[i] = (float) (out[i] / scale);
        }
        return out;
    }
}
