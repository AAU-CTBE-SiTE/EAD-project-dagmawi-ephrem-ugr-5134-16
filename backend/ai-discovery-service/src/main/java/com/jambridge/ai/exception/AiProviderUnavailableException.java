package com.jambridge.ai.exception;

/**
 * Thrown when the configured LLM provider (Ollama) is unreachable, times out, or fails at transport level.
 */
public class AiProviderUnavailableException extends RuntimeException {

    public AiProviderUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
