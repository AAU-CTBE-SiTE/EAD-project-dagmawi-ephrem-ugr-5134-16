package com.jambridge.ai.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.jambridge.ai.dto.CollaborationMode;
import com.jambridge.ai.dto.DiscoveryTarget;
import com.jambridge.ai.dto.ExperienceLevel;
import com.jambridge.ai.dto.RawExtractedCriteria;
import java.util.List;
import org.junit.jupiter.api.Test;

class CriteriaNormalizerTest {

    private final CriteriaNormalizer normalizer = new CriteriaNormalizer();

    @Test
    void normalizesEnumsRolesDeduplicatesAndPreservesCaseForGenresAndSkills() {
        RawExtractedCriteria raw = new RawExtractedCriteria(
                "players",
                "  funk jam  ",
                List.of("drummer", " Drummer ", "bassist", "  "),
                List.of("Neo-Soul", "neo-soul", "Jazz"),
                List.of("Ableton Live", "Mixing", "mixing"),
                "pro",
                "in person",
                "  Berlin ",
                "Germany",
                true,
                List.of("Mapped 'players' to MUSICIANS")
        );

        CriteriaNormalizer.NormalizationResult result = normalizer.normalize(raw);

        assertThat(result.criteria().target()).isEqualTo(DiscoveryTarget.MUSICIANS);
        assertThat(result.criteria().searchesMusicians()).isTrue();
        assertThat(result.criteria().searchesOpportunities()).isFalse();
        assertThat(result.criteria().experienceLevel()).isEqualTo(ExperienceLevel.PROFESSIONAL);
        assertThat(result.criteria().collaborationMode()).isEqualTo(CollaborationMode.ONSITE);
        assertThat(result.criteria().roles()).containsExactly("DRUMMER", "BASSIST");
        assertThat(result.criteria().genres()).containsExactly("Neo-Soul", "Jazz");
        assertThat(result.criteria().primaryGenre()).isEqualTo("Neo-Soul");
        assertThat(result.criteria().skills()).containsExactly("Ableton Live", "Mixing");
        assertThat(result.criteria().q()).isEqualTo("funk jam");
        assertThat(result.criteria().city()).isEqualTo("Berlin");
        assertThat(result.criteria().country()).isEqualTo("Germany");
        assertThat(result.criteria().onlyAvailableRoles()).isTrue();
        assertThat(result.warnings()).isEmpty();
    }

    @Test
    void dropsUnrecognizedEnumsAndDefaultsTargetToBothWithWarnings() {
        RawExtractedCriteria raw = new RawExtractedCriteria(
                "venues",
                "",
                List.of(),
                List.of(),
                List.of(),
                "wizard",
                "telepathic",
                "   ",
                null,
                null,
                List.of()
        );

        CriteriaNormalizer.NormalizationResult result = normalizer.normalize(raw);

        assertThat(result.criteria().target()).isEqualTo(DiscoveryTarget.BOTH);
        assertThat(result.criteria().searchesMusicians()).isTrue();
        assertThat(result.criteria().searchesOpportunities()).isTrue();
        assertThat(result.criteria().experienceLevel()).isNull();
        assertThat(result.criteria().collaborationMode()).isNull();
        assertThat(result.criteria().q()).isNull();
        assertThat(result.criteria().city()).isNull();
        assertThat(result.warnings()).hasSize(3);
    }

    @Test
    void capsOversizedListsAndTruncatesLongStrings() {
        List<String> twelveRoles = List.of(
                "r1", "r2", "r3", "r4", "r5", "r6", "r7", "r8", "r9", "r10", "r11", "r12"
        );
        String longQuery = "a".repeat(220);

        RawExtractedCriteria raw = new RawExtractedCriteria(
                "OPPORTUNITIES",
                longQuery,
                twelveRoles,
                List.of(),
                List.of(),
                "INTERMEDIATE",
                "remote",
                null,
                null,
                true,
                List.of("a1", "a2", "a3", "a4")
        );

        CriteriaNormalizer.NormalizationResult result = normalizer.normalize(raw);

        assertThat(result.criteria().roles()).hasSize(CriteriaNormalizer.MAX_LIST_ITEMS);
        assertThat(result.criteria().assumptions()).hasSize(CriteriaNormalizer.MAX_ASSUMPTIONS);
        assertThat(result.criteria().q()).hasSize(CriteriaNormalizer.MAX_FREE_TEXT_LENGTH);
        assertThat(result.warnings()).anyMatch(w -> w.contains("roles"));
        assertThat(result.warnings()).anyMatch(w -> w.contains("assumptions"));
        assertThat(result.warnings()).anyMatch(w -> w.contains("Truncated 'q'"));
    }

    @Test
    void handlesNullRawObjectGracefully() {
        CriteriaNormalizer.NormalizationResult result = normalizer.normalize(null);

        assertThat(result.criteria().target()).isEqualTo(DiscoveryTarget.BOTH);
        assertThat(result.criteria().primaryGenre()).isNull();
        assertThat(result.warnings()).isNotEmpty();
    }
}
