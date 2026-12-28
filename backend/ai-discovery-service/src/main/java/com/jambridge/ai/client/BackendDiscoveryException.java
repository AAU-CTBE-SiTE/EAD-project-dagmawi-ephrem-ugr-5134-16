package com.jambridge.ai.client;

/**
 * Wraps downstream read-only HTTP failures from {@code identity-service} or
 * {@code collaboration-service} so callers can distinguish auth rejections from outages.
 */
public class BackendDiscoveryException extends RuntimeException {

    private final String sourceService;
    private final boolean unauthorized;

    public BackendDiscoveryException(String sourceService, String message, boolean unauthorized, Throwable cause) {
        super(message, cause);
        this.sourceService = sourceService;
        this.unauthorized = unauthorized;
    }

    public String getSourceService() {
        return sourceService;
    }

    public boolean isUnauthorized() {
        return unauthorized;
    }
}
