package com.jambridge.ai.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.jambridge.ai.dto.CollaborationMode;
import com.jambridge.ai.dto.DiscoveryTarget;
import com.jambridge.ai.dto.ExperienceLevel;
import com.jambridge.ai.dto.ExtractedSearchCriteria;
import org.junit.jupiter.api.Test;

class FallbackCriteriaExtractorTest {

    private final FallbackCriteriaExtractor extractor = new FallbackCriteriaExtractor();

    @Test
    void extractsMusicianRoleGenreExperienceAndMode() {
        ExtractedSearchCriteria criteria = extractor.extract(
                "Looking for an advanced remote Neo-Soul bassist"
        );

        assertThat(criteria.target()).isEqualTo(DiscoveryTarget.MUSICIANS);
        assertThat(criteria.roles()).containsExactly("BASSIST");
        assertThat(criteria.genres()).contains("Neo-Soul");
        assertThat(criteria.experienceLevel()).isEqualTo(ExperienceLevel.ADVANCED);
        assertThat(criteria.collaborationMode()).isEqualTo(CollaborationMode.REMOTE);
        assertThat(criteria.q()).isNull();
    }

    @Test
    void detectsOpenOpportunitiesWhenQueryMentionsBandOrProject() {
        ExtractedSearchCriteria criteria = extractor.extract(
                "Indie Rock bands with open positions for intermediate players"
        );

        assertThat(criteria.target()).isEqualTo(DiscoveryTarget.BOTH);
        assertThat(criteria.genres()).contains("Indie Rock");
        assertThat(criteria.experienceLevel()).isEqualTo(ExperienceLevel.INTERMEDIATE);
        assertThat(criteria.onlyAvailableRoles()).isTrue();
    }

    @Test
    void fallsBackToFreeTextWhenNoKnownKeywordsMatch() {
        ExtractedSearchCriteria criteria = extractor.extract("vintage analog tape collective");

        assertThat(criteria.target()).isEqualTo(DiscoveryTarget.BOTH);
        assertThat(criteria.roles()).isEmpty();
        assertThat(criteria.genres()).isEmpty();
        assertThat(criteria.q()).isEqualTo("vintage analog tape collective");
    }
}
