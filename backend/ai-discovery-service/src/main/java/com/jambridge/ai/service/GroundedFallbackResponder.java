package com.jambridge.ai.service;

import com.jambridge.ai.dto.BackendDiscoveryResults;
import com.jambridge.ai.dto.ExtractedSearchCriteria;
import com.jambridge.ai.dto.MusicianCandidate;
import com.jambridge.ai.dto.MusicianMatch;
import com.jambridge.ai.dto.OpportunityCandidate;
import com.jambridge.ai.dto.OpportunityMatch;
import com.jambridge.ai.dto.OpportunityRoleCandidate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Generates concise, 100% factual match explanations and refinement suggestions directly from
 * returned backend records—used whenever Ollama is unavailable, returns invalid output, or
 * zero records are found.
 */
@Component
public class GroundedFallbackResponder {

    public FallbackNarrative build(ExtractedSearchCriteria criteria, BackendDiscoveryResults results) {
        List<MusicianMatch> musicianMatches = results.musicians().stream()
                .map(m -> new MusicianMatch(m, buildMusicianReason(m, criteria), "FALLBACK"))
                .toList();
        List<OpportunityMatch> opportunityMatches = results.opportunities().stream()
                .map(o -> new OpportunityMatch(o, buildOpportunityReason(o, criteria), "FALLBACK"))
                .toList();

        String summary = buildSummary(musicianMatches.size(), opportunityMatches.size(), results);
        List<String> refinements = buildRefinements(criteria, results);
        return new FallbackNarrative(summary, musicianMatches, opportunityMatches, refinements);
    }

    public String buildMusicianReason(MusicianCandidate musician, ExtractedSearchCriteria criteria) {
        List<String> facts = new ArrayList<>();
        if (musician.musicalRoles() != null && !musician.musicalRoles().isEmpty()) {
            facts.add("roles: " + String.join(", ", musician.musicalRoles()));
        }
        if (musician.genres() != null && !musician.genres().isEmpty()) {
            facts.add("genres: " + String.join(", ", musician.genres()));
        }
        if (musician.experienceLevel() != null) {
            facts.add("level: " + musician.experienceLevel());
        }
        if (musician.collaborationMode() != null) {
            facts.add("mode: " + musician.collaborationMode());
        }
        String location = formatLocation(musician.city(), musician.country());
        if (location != null) {
            facts.add("location: " + location);
        }
        if (facts.isEmpty()) {
            return "Discoverable musician profile returned by identity-service.";
        }
        return "Matches " + String.join(" · ", facts) + ".";
    }

    public String buildOpportunityReason(OpportunityCandidate opportunity, ExtractedSearchCriteria criteria) {
        List<String> facts = new ArrayList<>();
        if (opportunity.roleRequirements() != null && !opportunity.roleRequirements().isEmpty()) {
            String openRoles = opportunity.roleRequirements().stream()
                    .filter(r -> r.remainingPositions() > 0)
                    .map(OpportunityRoleCandidate::musicalRole)
                    .filter(Objects::nonNull)
                    .collect(Collectors.joining(", "));
            if (!openRoles.isBlank()) {
                facts.add("open roles: " + openRoles);
            }
        }
        if (opportunity.genre() != null && !opportunity.genre().isBlank()) {
            facts.add("genre: " + opportunity.genre());
        }
        if (opportunity.experienceLevel() != null) {
            facts.add("level: " + opportunity.experienceLevel());
        }
        if (opportunity.collaborationMode() != null) {
            facts.add("mode: " + opportunity.collaborationMode());
        }
        String location = formatLocation(opportunity.city(), opportunity.country());
        if (location != null) {
            facts.add("location: " + location);
        }
        facts.add(opportunity.remainingPositions() + " position(s) remaining");
        return "Open opportunity — " + String.join(" · ", facts) + ".";
    }

    private String buildSummary(int musicians, int opportunities, BackendDiscoveryResults results) {
        if (musicians == 0 && opportunities == 0) {
            return "No matching musicians or open opportunities were found for these filters.";
        }
        return "Found " + musicians + " musician match(es) (total " + results.totalMusicians() + ") and "
                + opportunities + " open opportunity match(es) (total " + results.totalOpportunities() + ").";
    }

    public List<String> buildRefinements(ExtractedSearchCriteria criteria, BackendDiscoveryResults results) {
        List<String> suggestions = new ArrayList<>();
        long total = results.totalMusicians() + results.totalOpportunities();
        if (total == 0) {
            if (criteria.city() != null || criteria.country() != null) {
                suggestions.add("Try broadening the location or switching to REMOTE collaboration.");
            }
            if (criteria.experienceLevel() != null) {
                suggestions.add("Remove the experience level filter to include more musicians and open roles.");
            }
            if (criteria.genres() != null && criteria.genres().size() > 1) {
                suggestions.add("Search with a single core genre for broader opportunity matches.");
            }
            if (suggestions.isEmpty()) {
                suggestions.add("Try simpler keywords like a single role (e.g., \"drummer\") or genre (e.g., \"Jazz\").");
            }
            return suggestions.stream().limit(3).toList();
        }

        if (criteria.city() == null && criteria.collaborationMode() == null) {
            suggestions.add("Add a city or collaboration mode (REMOTE, ONSITE, HYBRID) to narrow results.");
        }
        if (criteria.experienceLevel() == null) {
            suggestions.add("Specify an experience level (BEGINNER, INTERMEDIATE, ADVANCED, PROFESSIONAL).");
        }
        if (criteria.searchesMusicians() && (criteria.skills() == null || criteria.skills().isEmpty())) {
            suggestions.add("Include specific skills or tools (e.g., Ableton Live, Mixing) to refine musician matches.");
        }
        if (suggestions.isEmpty()) {
            suggestions.add("Try adding a second musical role or related genre to explore adjacent collaborations.");
        }
        return suggestions.stream().limit(3).toList();
    }

    private String formatLocation(String city, String country) {
        boolean hasCity = city != null && !city.isBlank();
        boolean hasCountry = country != null && !country.isBlank();
        if (hasCity && hasCountry) {
            return city + ", " + country;
        }
        if (hasCity) {
            return city;
        }
        return hasCountry ? country : null;
    }

    public record FallbackNarrative(
            String summary,
            List<MusicianMatch> musicianMatches,
            List<OpportunityMatch> opportunityMatches,
            List<String> refinementSuggestions
    ) {
    }
}
