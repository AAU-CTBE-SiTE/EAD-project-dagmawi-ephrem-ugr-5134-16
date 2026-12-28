package com.jambridge.ai.dto;

public record MusicianMatch(
        MusicianCandidate musician,
        String matchReason,
        String reasonSource
) {
}
