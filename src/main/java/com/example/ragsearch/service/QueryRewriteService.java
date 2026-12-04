package com.example.ragsearch.service;

import org.springframework.ai.chat.model.ChatModel;
import org.springframework.stereotype.Service;

/** Перефразирование запроса через LLM для улучшения полноты выдачи. */
@Service
public class QueryRewriteService {

    private static final String PROMPT =
        "Rewrite the user's search query so it retrieves more relevant documents. "
            + "Return only the rewritten query, no explanations. Query: ";

    private final ChatModel chatModel;

    public QueryRewriteService(ChatModel chatModel) {
        this.chatModel = chatModel;
    }

    public String rewrite(String query) {
        String raw = chatModel.call(PROMPT + query);
        return raw == null ? "" : raw.trim();
    }
}
