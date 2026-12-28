package com.jambridge.ai.service;

import com.jambridge.ai.dto.CollaborationMode;
import com.jambridge.ai.dto.DiscoveryTarget;
import com.jambridge.ai.dto.ExperienceLevel;
import com.jambridge.ai.dto.ExtractedSearchCriteria;
import com.jambridge.ai.dto.RawExtractedCriteria;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * Validates and normalizes raw LLM output into safe, strictly typed search criteria.
 * <p>
 * Treats LLM output as untrusted input: unrecognized enum values are dropped (never invented),
 * roles are uppercased to match {@code identity-service}, strings are bounded, and lists are
 * deduplicated and capped.
 */
@Component
public class CriteriaNormalizer {

    static final int MAX_LIST_ITEMS = 10;
    static final int MAX_ITEM_LENGTH = 80;
    static final int MAX_FREE_TEXT_LENGTH = 160;
    static final int MAX_LOCATION_LENGTH = 120;
    static final int MAX_ASSUMPTIONS = 3;

    public NormalizationResult normalize(RawExtractedCriteria raw) {
        List<String> warnings = new ArrayList<>();
        if (raw == null) {
            warnings.add("LLM returned empty criteria object; defaulting target to BOTH");
            return new NormalizationResult(
                    new ExtractedSearchCriteria(
                            DiscoveryTarget.BOTH, null, List.of(), List.of(), List.of(),
                            null, null, null, null, null, List.of()
                    ),
                    warnings
            );
        }

        DiscoveryTarget target = parseTarget(raw.target(), warnings);
        ExperienceLevel experienceLevel = parseExperienceLevel(raw.experienceLevel(), warnings);
        CollaborationMode collaborationMode = parseCollaborationMode(raw.collaborationMode(), warnings);

        List<String> roles = normalizeList(raw.roles(), true, MAX_LIST_ITEMS, MAX_ITEM_LENGTH, "roles", warnings);
        List<String> genres = normalizeList(raw.genres(), false, MAX_LIST_ITEMS, MAX_ITEM_LENGTH, "genres", warnings);
        List<String> skills = normalizeList(raw.skills(), false, MAX_LIST_ITEMS, MAX_ITEM_LENGTH, "skills", warnings);
        List<String> assumptions = normalizeList(
                raw.assumptions(), false, MAX_ASSUMPTIONS, MAX_FREE_TEXT_LENGTH, "assumptions", warnings
        );

        String q = normalizeText(raw.q(), MAX_FREE_TEXT_LENGTH, "q", warnings);
        String city = normalizeText(raw.city(), MAX_LOCATION_LENGTH, "city", warnings);
        String country = normalizeText(raw.country(), MAX_LOCATION_LENGTH, "country", warnings);

        ExtractedSearchCriteria criteria = new ExtractedSearchCriteria(
                target,
                q,
                roles,
                genres,
                skills,
                experienceLevel,
                collaborationMode,
                city,
                country,
                raw.onlyAvailableRoles(),
                assumptions
        );
        return new NormalizationResult(criteria, List.copyOf(warnings));
    }

    private DiscoveryTarget parseTarget(String value, List<String> warnings) {
        String token = normalizeToken(value);
        if (token == null) {
            warnings.add("target was omitted; defaulting to BOTH");
            return DiscoveryTarget.BOTH;
        }
        return switch (token) {
            case "MUSICIANS", "MUSICIAN", "PEOPLE", "PLAYERS", "ARTISTS" -> DiscoveryTarget.MUSICIANS;
            case "OPPORTUNITIES", "OPPORTUNITY", "PROJECTS", "PROJECT", "GIGS", "BANDS", "ROLES" ->
                    DiscoveryTarget.OPPORTUNITIES;
            case "BOTH", "ALL", "ANY" -> DiscoveryTarget.BOTH;
            default -> {
                warnings.add("Unrecognized target '" + value.trim() + "'; defaulting to BOTH");
                yield DiscoveryTarget.BOTH;
            }
        };
    }

    private ExperienceLevel parseExperienceLevel(String value, List<String> warnings) {
        String token = normalizeToken(value);
        if (token == null) {
            return null;
        }
        return switch (token) {
            case "BEGINNER", "ENTRY", "NOVICE", "STARTER" -> ExperienceLevel.BEGINNER;
            case "INTERMEDIATE", "MID", "MID_LEVEL" -> ExperienceLevel.INTERMEDIATE;
            case "ADVANCED", "EXPERIENCED", "SENIOR" -> ExperienceLevel.ADVANCED;
            case "PROFESSIONAL", "PRO", "EXPERT" -> ExperienceLevel.PROFESSIONAL;
            default -> {
                warnings.add("Dropped unrecognized experienceLevel '" + value.trim() + "'");
                yield null;
            }
        };
    }

    private CollaborationMode parseCollaborationMode(String value, List<String> warnings) {
        String token = normalizeToken(value);
        if (token == null) {
            return null;
        }
        return switch (token) {
            case "REMOTE", "ONLINE", "VIRTUAL" -> CollaborationMode.REMOTE;
            case "ONSITE", "ON_SITE", "IN_PERSON", "LOCAL", "STUDIO" -> CollaborationMode.ONSITE;
            case "HYBRID", "BOTH" -> CollaborationMode.HYBRID;
            default -> {
                warnings.add("Dropped unrecognized collaborationMode '" + value.trim() + "'");
                yield null;
            }
        };
    }

    private String normalizeToken(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return raw.trim()
                .toUpperCase(Locale.ROOT)
                .replace('-', '_')
                .replaceAll("\\s+", "_");
    }

    private String normalizeText(String raw, int maxLength, String fieldName, List<String> warnings) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.length() > maxLength) {
            warnings.add("Truncated '" + fieldName + "' to " + maxLength + " characters");
            return trimmed.substring(0, maxLength).trim();
        }
        return trimmed;
    }

    private List<String> normalizeList(
            List<String> rawItems,
            boolean uppercase,
            int maxItems,
            int maxItemLength,
            String fieldName,
            List<String> warnings
    ) {
        if (rawItems == null || rawItems.isEmpty()) {
            return List.of();
        }
        Set<String> seenKeys = new LinkedHashSet<>();
        List<String> result = new ArrayList<>();
        for (String item : rawItems) {
            if (item == null || item.isBlank()) {
                continue;
            }
            if (result.size() >= maxItems) {
                warnings.add("Capped '" + fieldName + "' to " + maxItems + " items");
                break;
            }
            String cleaned = item.trim();
            if (cleaned.length() > maxItemLength) {
                cleaned = cleaned.substring(0, maxItemLength).trim();
                warnings.add("Truncated item in '" + fieldName + "' to " + maxItemLength + " characters");
            }
            if (uppercase) {
                cleaned = cleaned.toUpperCase(Locale.ROOT);
            }
            String dedupeKey = cleaned.toLowerCase(Locale.ROOT);
            if (seenKeys.add(dedupeKey)) {
                result.add(cleaned);
            }
        }
        return List.copyOf(result);
    }

    public record NormalizationResult(ExtractedSearchCriteria criteria, List<String> warnings) {
    }
}
