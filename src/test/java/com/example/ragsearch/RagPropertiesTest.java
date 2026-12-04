package com.example.ragsearch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.ragsearch.config.RagProperties;
import org.junit.jupiter.api.Test;

class RagPropertiesTest {

    @Test
    void acceptsValidValues() {
        RagProperties props = new RagProperties(25, 8000, 5);
        assertThat(props.maxUploadMbOrDefault()).isEqualTo(25);
        assertThat(props.llmTimeoutMsOrDefault()).isEqualTo(8000);
        assertThat(props.searchTopKOrDefault()).isEqualTo(5);
    }

    @Test
    void providesDefaultsWhenNull() {
        RagProperties props = new RagProperties(null, null, null);
        assertThat(props.maxUploadMbOrDefault()).isEqualTo(25);
        assertThat(props.llmTimeoutMsOrDefault()).isEqualTo(8000);
        assertThat(props.searchTopKOrDefault()).isEqualTo(5);
    }

    @Test
    void rejectsTooSmallLlmTimeout() {
        assertThatThrownBy(() -> new RagProperties(25, 100, 5))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsZeroTopK() {
        assertThatThrownBy(() -> new RagProperties(25, 8000, 0))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsZeroUploadLimit() {
        assertThatThrownBy(() -> new RagProperties(0, 8000, 5))
            .isInstanceOf(IllegalArgumentException.class);
    }
}
