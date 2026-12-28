package com.jambridge.ai.service;

import com.jambridge.ai.dto.CollaborationMode;
import com.jambridge.ai.dto.DiscoveryTarget;
import com.jambridge.ai.dto.ExperienceLevel;
import com.jambridge.ai.dto.ExtractedSearchCriteria;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Deterministic keyword-based criteria parser used automatically when Ollama is unavailable,
 * times out, or produces invalid JSON so JamBridge discovery remains functional.
 */
@Component
public class FallbackCriteriaExtractor {

    private static final Map<String, String> ROLE_KEYWORDS = new LinkedHashMap<>();
    private static final Map<String, String> GENRE_KEYWORDS = new LinkedHashMap<>();

    static {
        ROLE_KEYWORDS.put("drummer", "DRUMMER");
        ROLE_KEYWORDS.put("drums", "DRUMMER");
        ROLE_KEYWORDS.put("bassist", "BASSIST");
        ROLE_KEYWORDS.put("bass", "BASSIST");
        ROLE_KEYWORDS.put("guitarist", "GUITARIST");
        ROLE_KEYWORDS.put("guitar", "GUITARIST");
        ROLE_KEYWORDS.put("vocalist", "VOCALIST");
        ROLE_KEYWORDS.put("singer", "VOCALIST");
        ROLE_KEYWORDS.put("vocals", "VOCALIST");
        ROLE_KEYWORDS.put("keyboardist", "KEYBOARDIST");
        ROLE_KEYWORDS.put("keys", "KEYBOARDIST");
        ROLE_KEYWORDS.put("pianist", "PIANIST");
        ROLE_KEYWORDS.put("piano", "PIANIST");
        ROLE_KEYWORDS.put("producer", "PRODUCER");
        ROLE_KEYWORDS.put("dj", "DJ");
        ROLE_KEYWORDS.put("saxophonist", "SAXOPHONIST");
        ROLE_KEYWORDS.put("violinist", "VIOLINIST");
        ROLE_KEYWORDS.put("cellist", "CELLIST");
        ROLE_KEYWORDS.put("songwriter", "SONGWRITER");
        ROLE_KEYWORDS.put("engineer", "ENGINEER");

        GENRE_KEYWORDS.put("neo-soul", "Neo-Soul");
        GENRE_KEYWORDS.put("neo soul", "Neo-Soul");
        GENRE_KEYWORDS.put("indie rock", "Indie Rock");
        GENRE_KEYWORDS.put("hip-hop", "Hip-Hop");
        GENRE_KEYWORDS.put("hip hop", "Hip-Hop");
        GENRE_KEYWORDS.put("lo-fi", "Lo-Fi");
        GENRE_KEYWORDS.put("r&b", "R&B");
        GENRE_KEYWORDS.put("jazz", "Jazz");
        GENRE_KEYWORDS.put("rock", "Rock");
        GENRE_KEYWORDS.put("funk", "Funk");
        GENRE_KEYWORDS.put("pop", "Pop");
        GENRE_KEYWORDS.put("soul", "Soul");
        GENRE_KEYWORDS.put("metal", "Metal");
        GENRE_KEYWORDS.put("folk", "Folk");
        GENRE_KEYWORDS.put("blues", "Blues");
        GENRE_KEYWORDS.put("electronic", "Electronic");
        GENRE_KEYWORDS.put("classical", "Classical");
        GENRE_KEYWORDS.put("indie", "Indie");
    }

    public ExtractedSearchCriteria extract(String rawQuery) {
        String query = rawQuery == null ? "" : rawQuery.trim();
        String lower = query.toLowerCase(Locale.ROOT);

        DiscoveryTarget target = detectTarget(lower);
        ExperienceLevel experience = detectExperience(lower);
        CollaborationMode mode = detectMode(lower);
        List<String> roles = matchKeywords(lower, ROLE_KEYWORDS);
        List<String> genres = matchKeywords(lower, GENRE_KEYWORDS);
        Boolean onlyAvailableRoles = containsAny(lower, "open", "available", "recruiting", "hiring", "looking for")
                && target != DiscoveryTarget.MUSICIANS ? Boolean.TRUE : null;

        // Only pass raw query as free-text filter if no structured role/genre/enum matched.
        String freeText = (roles.isEmpty() && genres.isEmpty() && experience == null && mode == null && !query.isBlank())
                ? (query.length() > 120 ? query.substring(0, 120).trim() : query)
                : null;

        List<String> assumptions = new ArrayList<>();
        assumptions.add("Extracted deterministically via keyword rules while AI model was unavailable");
        if (freeText != null) {
            assumptions.add("Used full query as free-text search because no known role or genre matched");
        }

        return new ExtractedSearchCriteria(
                target,
                freeText,
                roles,
                genres,
                List.of(),
                experience,
                mode,
                null,
                null,
                onlyAvailableRoles,
                List.copyOf(assumptions)
        );
    }

    private DiscoveryTarget detectTarget(String lower) {
        boolean wantsOpp = containsAny(
                lower, "opportunity", "opportunities", "project", "projects",
                "band", "bands", "gig", "gigs", "open role", "open position", "join"
        );
        boolean wantsMusician = containsAny(
                lower, "musician", "musicians", "player", "players", "collaborator",
                "collaborators", "vocalist", "singer", "drummer", "bassist", "guitarist", "producer"
        );
        if (wantsOpp && !wantsMusician) {
            return DiscoveryTarget.OPPORTUNITIES;
        }
        if (wantsMusician && !wantsOpp) {
            return DiscoveryTarget.MUSICIANS;
        }
        return DiscoveryTarget.BOTH;
    }

    private ExperienceLevel detectExperience(String lower) {
        if (containsWord(lower, "beginner") || containsWord(lower, "novice")) {
            return ExperienceLevel.BEGINNER;
        }
        if (containsWord(lower, "intermediate")) {
            return ExperienceLevel.INTERMEDIATE;
        }
        if (containsWord(lower, "advanced") || containsWord(lower, "experienced")) {
            return ExperienceLevel.ADVANCED;
        }
        if (containsWord(lower, "professional") || containsWord(lower, "pro")) {
            return ExperienceLevel.PROFESSIONAL;
        }
        return null;
    }

    private CollaborationMode detectMode(String lower) {
        if (containsWord(lower, "remote") || containsWord(lower, "online")) {
            return CollaborationMode.REMOTE;
        }
        if (containsWord(lower, "hybrid")) {
            return CollaborationMode.HYBRID;
        }
        if (containsWord(lower, "onsite") || containsWord(lower, "on-site") || lower.contains("in person")) {
            return CollaborationMode.ONSITE;
        }
        return null;
    }

    private List<String> matchKeywords(String lower, Map<String, String> dictionary) {
        Set<String> matches = new LinkedHashSet<>();
        for (Map.Entry<String, String> entry : dictionary.entrySet()) {
            String key = entry.getKey();
            boolean matched = key.contains(" ") || key.contains("-") || key.contains("&")
                    ? lower.contains(key)
                    : containsWord(lower, key);
            if (matched) {
                matches.add(entry.getValue());
            }
        }
        return List.copyOf(matches);
    }

    private boolean containsAny(String lower, String... phrases) {
        for (String phrase : phrases) {
            if (lower.contains(phrase)) {
                return true;
            }
        }
        return false;
    }

    private boolean containsWord(String lower, String word) {
        return Pattern.compile("\\b" + Pattern.quote(word) + "\\b").matcher(lower).find();
    }
}
