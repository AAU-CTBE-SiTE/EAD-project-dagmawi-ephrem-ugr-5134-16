package com.jambridge.collaboration.repository;

import com.jambridge.collaboration.dto.OpportunitySearchCriteria;
import com.jambridge.collaboration.entity.CollaborationMode;
import com.jambridge.collaboration.entity.ExperienceLevel;
import com.jambridge.collaboration.entity.Opportunity;
import com.jambridge.collaboration.entity.OpportunityRoleRequirement;
import com.jambridge.collaboration.entity.OpportunityStatus;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.data.jpa.domain.Specification;

public final class OpportunitySpecifications {

    private OpportunitySpecifications() {
    }

    public static Specification<Opportunity> matching(OpportunitySearchCriteria criteria, Instant now) {
        // Never leak unpublished drafts through public discovery.
        Specification<Opportunity> spec = (root, query, cb) ->
                cb.notEqual(root.get("status"), OpportunityStatus.DRAFT);

        if (criteria == null) {
            return spec.and(matchesEffectiveStatus(OpportunityStatus.OPEN, now));
        }

        OpportunityStatus targetStatus = criteria.status() != null ? criteria.status() : OpportunityStatus.OPEN;
        spec = spec.and(matchesEffectiveStatus(targetStatus, now));

        if (hasText(criteria.query())) {
            spec = spec.and(textMatches(criteria.query()));
        }
        if (hasText(criteria.genre())) {
            spec = spec.and(equalsIgnoreCase("genre", criteria.genre()));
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

        List<String> roles = normalizeUpper(criteria.roles());
        if (!roles.isEmpty() || criteria.onlyAvailableRoles()) {
            spec = spec.and(matchesRoleRequirement(roles, criteria.onlyAvailableRoles()));
        }
        return spec;
    }

    private static Specification<Opportunity> matchesEffectiveStatus(OpportunityStatus target, Instant now) {
        return (root, query, cb) -> switch (target) {
            // Drafts are strictly private to /mine; return zero rows if requested via discovery.
            case DRAFT -> cb.disjunction();
            case OPEN, PAUSED -> cb.and(
                    cb.equal(root.get("status"), target),
                    cb.or(
                            cb.isNull(root.get("deadline")),
                            cb.greaterThan(root.get("deadline"), now)
                    )
            );
            case EXPIRED -> cb.or(
                    cb.equal(root.get("status"), OpportunityStatus.EXPIRED),
                    cb.and(
                            root.get("status").in(OpportunityStatus.OPEN, OpportunityStatus.PAUSED),
                            cb.isNotNull(root.get("deadline")),
                            cb.lessThanOrEqualTo(root.get("deadline"), now)
                    )
            );
            case FILLED, CLOSED -> cb.equal(root.get("status"), target);
        };
    }

    private static Specification<Opportunity> textMatches(String rawQuery) {
        String pattern = "%" + rawQuery.trim().toLowerCase(Locale.ROOT) + "%";
        return (root, query, cb) -> cb.or(
                cb.like(cb.lower(root.get("title")), pattern),
                cb.like(cb.lower(cb.coalesce(root.get("description"), "")), pattern)
        );
    }

    private static Specification<Opportunity> hasExperienceLevel(ExperienceLevel level) {
        return (root, query, cb) -> cb.equal(root.get("experienceLevel"), level);
    }

    private static Specification<Opportunity> hasCollaborationMode(CollaborationMode mode) {
        return (root, query, cb) -> cb.equal(root.get("collaborationMode"), mode);
    }

    private static Specification<Opportunity> equalsIgnoreCase(String field, String value) {
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        return (root, query, cb) -> cb.equal(cb.lower(cb.coalesce(root.get(field), "")), normalized);
    }

    private static Specification<Opportunity> matchesRoleRequirement(
            List<String> upperRoles,
            boolean onlyAvailableRoles
    ) {
        return (root, query, cb) -> {
            // EXISTS subquery prevents duplicate rows when an opportunity matches multiple roles.
            Subquery<UUID> subquery = query.subquery(UUID.class);
            Root<OpportunityRoleRequirement> reqRoot = subquery.from(OpportunityRoleRequirement.class);
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(reqRoot.get("opportunity"), root));
            if (!upperRoles.isEmpty()) {
                predicates.add(cb.upper(reqRoot.get("musicalRole")).in(upperRoles));
            }
            if (onlyAvailableRoles) {
                predicates.add(cb.lessThan(reqRoot.get("filledPositions"), reqRoot.get("openPositions")));
            }
            subquery.select(reqRoot.get("id")).where(predicates.toArray(Predicate[]::new));
            return cb.exists(subquery);
        };
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private static List<String> normalizeUpper(List<String> values) {
        if (values == null) {
            return List.of();
        }
        return values.stream()
                .filter(OpportunitySpecifications::hasText)
                .map(v -> v.trim().toUpperCase(Locale.ROOT))
                .distinct()
                .toList();
    }
}
