package com.jambridge.identity.repository;

import com.jambridge.identity.dto.MusicianSearchCriteria;
import com.jambridge.identity.entity.CollaborationMode;
import com.jambridge.identity.entity.ExperienceLevel;
import com.jambridge.identity.entity.MusicianProfile;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.data.jpa.domain.Specification;

public final class MusicianProfileSpecifications {

    private MusicianProfileSpecifications() {
    }

    public static Specification<MusicianProfile> matching(MusicianSearchCriteria criteria) {
        // Mandatory baseline: non-discoverable profiles must never appear in discovery results.
        Specification<MusicianProfile> spec = isDiscoverable();

        if (criteria == null) {
            return spec;
        }
        if (hasText(criteria.query())) {
            spec = spec.and(textMatches(criteria.query()));
        }
        if (criteria.experienceLevel() != null) {
            spec = spec.and(hasExperienceLevel(criteria.experienceLevel()));
        }
        if (criteria.collaborationMode() != null) {
            spec = spec.and(hasCollaborationMode(criteria.collaborationMode()));
        }
        if (hasText(criteria.city())) {
            spec = spec.and(equalsIgnoreCase("city", criteria.city()));
        }
        if (hasText(criteria.country())) {
            spec = spec.and(equalsIgnoreCase("country", criteria.country()));
        }

        List<String> roles = normalizeLower(criteria.roles());
        if (!roles.isEmpty()) {
            spec = spec.and(hasAnyElementInCollection("musicalRoles", roles));
        }
        List<String> genres = normalizeLower(criteria.genres());
        if (!genres.isEmpty()) {
            spec = spec.and(hasAnyElementInCollection("genres", genres));
        }
        List<String> skills = normalizeLower(criteria.skills());
        if (!skills.isEmpty()) {
            spec = spec.and(hasAnyElementInCollection("skills", skills));
        }
        return spec;
    }

    private static Specification<MusicianProfile> isDiscoverable() {
        return (root, query, cb) -> cb.isTrue(root.get("discoverable"));
    }

    private static Specification<MusicianProfile> textMatches(String rawQuery) {
        String pattern = "%" + rawQuery.trim().toLowerCase(Locale.ROOT) + "%";
        return (root, query, cb) -> cb.or(
                cb.like(cb.lower(root.get("displayName")), pattern),
                cb.like(cb.lower(cb.coalesce(root.get("bio"), "")), pattern)
        );
    }

    private static Specification<MusicianProfile> hasExperienceLevel(ExperienceLevel level) {
        return (root, query, cb) -> cb.equal(root.get("experienceLevel"), level);
    }

    private static Specification<MusicianProfile> hasCollaborationMode(CollaborationMode mode) {
        return (root, query, cb) -> cb.equal(root.get("collaborationMode"), mode);
    }

    private static Specification<MusicianProfile> equalsIgnoreCase(String field, String value) {
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        return (root, query, cb) -> cb.equal(cb.lower(cb.coalesce(root.get(field), "")), normalized);
    }

    private static Specification<MusicianProfile> hasAnyElementInCollection(
            String attributeName,
            List<String> lowerValues
    ) {
        return (root, query, cb) -> {
            // EXISTS subquery avoids row multiplication from collection joins and keeps pagination counts exact.
            Subquery<UUID> subquery = query.subquery(UUID.class);
            Root<MusicianProfile> subRoot = subquery.from(MusicianProfile.class);
            Join<MusicianProfile, String> collectionJoin = subRoot.join(attributeName);
            subquery.select(subRoot.get("id"))
                    .where(
                            cb.equal(subRoot.get("id"), root.get("id")),
                            cb.lower(collectionJoin).in(lowerValues)
                    );
            return cb.exists(subquery);
        };
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private static List<String> normalizeLower(List<String> values) {
        if (values == null) {
            return List.of();
        }
        return values.stream()
                .filter(MusicianProfileSpecifications::hasText)
                .map(v -> v.trim().toLowerCase(Locale.ROOT))
                .distinct()
                .toList();
    }
}
