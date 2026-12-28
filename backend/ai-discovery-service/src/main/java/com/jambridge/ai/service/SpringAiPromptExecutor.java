package com.jambridge.ai.service;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Component;

/**
 * Thin wrapper around Spring AI's fluent {@link ChatClient} call chain so service logic
 * stays easy to read and unit test without deep Mockito stubbing.
 */
@Component
public class SpringAiPromptExecutor {

    private final ChatClient ollamaChatClient;

    public SpringAiPromptExecutor(ChatClient ollamaChatClient) {
        this.ollamaChatClient = ollamaChatClient;
    }

    public String complete(String systemPrompt, String userPrompt) {
        return ollamaChatClient.prompt()
                .system(systemPrompt)
                .user(userPrompt)
                .call()
                .content();
    }
}
