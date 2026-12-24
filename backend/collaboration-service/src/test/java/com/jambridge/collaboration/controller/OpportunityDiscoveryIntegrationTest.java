package com.jambridge.collaboration.controller;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jambridge.collaboration.entity.CollaborationMode;
import com.jambridge.collaboration.entity.ExperienceLevel;
import com.jambridge.collaboration.entity.Opportunity;
import com.jambridge.collaboration.entity.OpportunityRoleRequirement;
import com.jambridge.collaboration.entity.OpportunityStatus;
import com.jambridge.collaboration.repository.OpportunityRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class OpportunityDiscoveryIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private OpportunityRepository opportunityRepository;

    private Opportunity seed(
            String title,
            String genre,
            ExperienceLevel level,
            CollaborationMode mode,
            String city,
            String country,
            OpportunityStatus status,
            Instant deadline,
            OpportunityRoleRequirement... roles
    ) {
        Opportunity opp = new Opportunity(UUID.randomUUID(), title, level, mode);
        opp.setDescription("Recording session for " + title);
        opp.setGenre(genre);
        opp.setCity(city);
        opp.setCountry(country);
        opp.setStatus(status);
        opp.setDeadline(deadline);
        for (OpportunityRoleRequirement role : roles) {
            opp.addRoleRequirement(role);
        }
        return opportunityRepository.saveAndFlush(opp);
    }

    @Test
    void defaultsToNonExpiredOpenOpportunitiesAndBlocksDraftLeak() throws Exception {
        UUID viewer = UUID.randomUUID();
        seed("Open Future", "Jazz", ExperienceLevel.ADVANCED, CollaborationMode.REMOTE,
                "Addis Ababa", "Ethiopia", OpportunityStatus.OPEN,
                Instant.now().plus(7, ChronoUnit.DAYS),
                new OpportunityRoleRequirement("SAXOPHONIST", 1));
        seed("Open No Deadline", "Jazz", ExperienceLevel.ADVANCED, CollaborationMode.REMOTE,
                "Addis Ababa", "Ethiopia", OpportunityStatus.OPEN,
                null,
                new OpportunityRoleRequirement("PIANIST", 1));
        seed("Open Expired", "Jazz", ExperienceLevel.ADVANCED, CollaborationMode.REMOTE,
                "Addis Ababa", "Ethiopia", OpportunityStatus.OPEN,
                Instant.now().minus(1, ChronoUnit.DAYS),
                new OpportunityRoleRequirement("DRUMMER", 1));
        seed("Secret Draft", "Jazz", ExperienceLevel.ADVANCED, CollaborationMode.REMOTE,
                "Addis Ababa", "Ethiopia", OpportunityStatus.DRAFT,
                Instant.now().plus(7, ChronoUnit.DAYS),
                new OpportunityRoleRequirement("BASSIST", 1));
        seed("Paused Opp", "Jazz", ExperienceLevel.ADVANCED, CollaborationMode.REMOTE,
                "Addis Ababa", "Ethiopia", OpportunityStatus.PAUSED,
                Instant.now().plus(7, ChronoUnit.DAYS),
                new OpportunityRoleRequirement("GUITARIST", 1));

        // Default discovery returns ONLY the 2 active OPEN opportunities
        mockMvc.perform(get("/api/v1/opportunities")
                        .with(jwt().jwt(j -> j.subject(viewer.toString())))
                        .param("sortBy", "title"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].title").value("Open Future"))
                .andExpect(jsonPath("$.content[1].title").value("Open No Deadline"));

        // Drafts cannot be queried via discovery
        mockMvc.perform(get("/api/v1/opportunities")
                        .with(jwt().jwt(j -> j.subject(viewer.toString())))
                        .param("status", "DRAFT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        // Lazy EXPIRED filter finds the past-deadline OPEN opportunity
        mockMvc.perform(get("/api/v1/opportunities")
                        .with(jwt().jwt(j -> j.subject(viewer.toString())))
                        .param("status", "EXPIRED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Open Expired"))
                .andExpect(jsonPath("$.content[0].status").value("EXPIRED"))
                .andExpect(jsonPath("$.content[0].expired").value(true));
    }

    @Test
    void filtersByMultipleRolesWithoutDuplicatesAndSupportsOnlyAvailableRoles() throws Exception {
        UUID viewer = UUID.randomUUID();
        OpportunityRoleRequirement filledGuitar = new OpportunityRoleRequirement("GUITARIST", 1);
        filledGuitar.incrementFilledPositions();
        OpportunityRoleRequirement openDrums = new OpportunityRoleRequirement("DRUMMER", 2);

        seed("Funk Collective", "Funk", ExperienceLevel.INTERMEDIATE, CollaborationMode.HYBRID,
                "Addis Ababa", "Ethiopia", OpportunityStatus.OPEN,
                Instant.now().plus(10, ChronoUnit.DAYS),
                filledGuitar, openDrums);

        // Matches BOTH roles on the same opportunity -> returns ONCE
        mockMvc.perform(get("/api/v1/opportunities")
                        .with(jwt().jwt(j -> j.subject(viewer.toString())))
                        .param("role", "guitarist", "drummer")
                        .param("genre", "funk")
                        .param("city", "addis ababa")
                        .param("country", "ethiopia")
                        .param("experienceLevel", "INTERMEDIATE")
                        .param("collaborationMode", "HYBRID")
                        .param("q", "collective"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Funk Collective"));

        // Guitarist slot is already filled -> excluded when onlyAvailableRoles=true
        mockMvc.perform(get("/api/v1/opportunities")
                        .with(jwt().jwt(j -> j.subject(viewer.toString())))
                        .param("role", "guitarist")
                        .param("onlyAvailableRoles", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        // Drummer slot still has remaining capacity -> included
        mockMvc.perform(get("/api/v1/opportunities")
                        .with(jwt().jwt(j -> j.subject(viewer.toString())))
                        .param("role", "drummer")
                        .param("onlyAvailableRoles", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void paginatesAndClampsPageSize() throws Exception {
        UUID viewer = UUID.randomUUID();
        seed("Alpha", "Rock", ExperienceLevel.BEGINNER, CollaborationMode.REMOTE,
                null, null, OpportunityStatus.OPEN, null,
                new OpportunityRoleRequirement("VOCALIST", 1));
        seed("Beta", "Rock", ExperienceLevel.BEGINNER, CollaborationMode.REMOTE,
                null, null, OpportunityStatus.OPEN, null,
                new OpportunityRoleRequirement("BASSIST", 1));
        seed("Gamma", "Rock", ExperienceLevel.BEGINNER, CollaborationMode.REMOTE,
                null, null, OpportunityStatus.OPEN, null,
                new OpportunityRoleRequirement("DRUMMER", 1));

        mockMvc.perform(get("/api/v1/opportunities")
                        .with(jwt().jwt(j -> j.subject(viewer.toString())))
                        .param("page", "0")
                        .param("size", "2")
                        .param("sortBy", "title"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.hasNext").value(true))
                .andExpect(jsonPath("$.content[0].title").value("Alpha"))
                .andExpect(jsonPath("$.content[1].title").value("Beta"));

        mockMvc.perform(get("/api/v1/opportunities")
                        .with(jwt().jwt(j -> j.subject(viewer.toString())))
                        .param("size", "999"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(50));
    }
}
