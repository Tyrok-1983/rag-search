package com.example.ragsearch.it;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

import java.util.List;

/** Стабильная заглушка LLM: полный цикл офлайн, деградация не срабатывает. */
@TestConfiguration
public class StubLlmConfig {

    @Bean
    public ChatModel stubChatModel() {
        return prompt -> new ChatResponse(
            List.of(new Generation(new AssistantMessage("stub answer")))
        );
    }

}
