package com.jambridge.ai.exception;

/**
 * Thrown when the LLM responds, but its output is blank or cannot be parsed into the expected schema.
 */
public class InvalidExtractionOutputException extends RuntimeException {

    public InvalidExtractionOutputException(String message) {
        super(message);
    }

    public InvalidExtractionOutputException(String message, Throwable cause) {
        super(message, cause);
    }
}
