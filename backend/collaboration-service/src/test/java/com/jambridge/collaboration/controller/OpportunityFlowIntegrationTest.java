package com.jambridge.collaboration.controller;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jambridge.collaboration.entity.Opportunity;
import com.jambridge.collaboration.repository.OpportunityRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class OpportunityFlowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private OpportunityRepository opportunityRepository;

    private String createDraft(UUID creatorId, Instant deadline) throws Exception {
        String deadlineJson = deadline == null ? "null" : "\"" + deadline + "\"";
        String body = """
                {
                  "title": "  Midnight Funk EP  ",
                  "description": "Looking to record 4 tight tracks remotely",
                  "genre": "Funk",
                  "experienceLevel": "INTERMEDIATE",
                  "collaborationMode": "REMOTE",
                  "city": "Addis Ababa",
                  "country": "Ethiopia",
                  "deadline": %s,
                  "roleRequirements": [
                    {"musicalRole": " bassist ", "openPositions": 1},
                    {"musicalRole": "drummer", "openPositions": 2}
                  ]
                }
                """.formatted(deadlineJson);

        MvcResult result = mockMvc.perform(post("/api/v1/opportunities")
                        .with(jwt().jwt(j -> j.subject(creatorId.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.title").value("Midnight Funk EP"))
                .andExpect(jsonPath("$.totalOpenPositions").value(3))
                .andExpect(jsonPath("$.totalFilledPositions").value(0))
                .andExpect(jsonPath("$.remainingPositions").value(3))
                .andExpect(jsonPath("$.roleRequirements[0].musicalRole").value("BASSIST"))
                .andExpect(jsonPath("$.roleRequirements[1].musicalRole").value("DRUMMER"))
                .andReturn();

        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asText();
    }

    @Test
    void hidesDraftFromNonOwnersAndEnforcesLifecycleTransitions() throws Exception {
        UUID creator = UUID.randomUUID();
        UUID otherUser = UUID.randomUUID();

        String oppId = createDraft(creator, Instant.now().plus(14, ChronoUnit.DAYS));

        // Draft hidden from non-owner (404, not 403)
        mockMvc.perform(get("/api/v1/opportunities/" + oppId)
                        .with(jwt().jwt(j -> j.subject(otherUser.toString()))))
                .andExpect(status().isNotFound());

        // Owner sees it in /mine
        mockMvc.perform(get("/api/v1/opportunities/mine")
                        .with(jwt().jwt(j -> j.subject(creator.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(oppId));

        // Publish: DRAFT -> OPEN
        mockMvc.perform(patch("/api/v1/opportunities/" + oppId + "/status")
                        .with(jwt().jwt(j -> j.subject(creator.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "OPEN"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OPEN"));

        // Now visible to non-owner, but non-owner cannot mutate (403)
        mockMvc.perform(get("/api/v1/opportunities/" + oppId)
                        .with(jwt().jwt(j -> j.subject(otherUser.toString()))))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/v1/opportunities/" + oppId + "/status")
                        .with(jwt().jwt(j -> j.subject(otherUser.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "CLOSED"}
                                """))
                .andExpect(status().isForbidden());

        // System-managed statuses rejected
        mockMvc.perform(patch("/api/v1/opportunities/" + oppId + "/status")
                        .with(jwt().jwt(j -> j.subject(creator.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "FILLED"}
                                """))
                .andExpect(status().isConflict());

        // OPEN -> PAUSED -> OPEN -> CLOSED
        mockMvc.perform(patch("/api/v1/opportunities/" + oppId + "/status")
                        .with(jwt().jwt(j -> j.subject(creator.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "PAUSED"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAUSED"));

        mockMvc.perform(patch("/api/v1/opportunities/" + oppId + "/status")
                        .with(jwt().jwt(j -> j.subject(creator.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "OPEN"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OPEN"));

        mockMvc.perform(patch("/api/v1/opportunities/" + oppId + "/status")
                        .with(jwt().jwt(j -> j.subject(creator.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "CLOSED"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"));

        // CLOSED is terminal
        mockMvc.perform(patch("/api/v1/opportunities/" + oppId + "/status")
                        .with(jwt().jwt(j -> j.subject(creator.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "OPEN"}
                                """))
                .andExpect(status().isConflict());
    }

    @Test
    void protectsPublishedRoleRequirementsFromRemovalWhileAllowingGrowth() throws Exception {
        UUID creator = UUID.randomUUID();
        String oppId = createDraft(creator, null);

        mockMvc.perform(patch("/api/v1/opportunities/" + oppId + "/status")
                        .with(jwt().jwt(j -> j.subject(creator.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "OPEN"}
                                """))
                .andExpect(status().isOk());

        // Attempting to drop DRUMMER after publishing fails with 409
        mockMvc.perform(put("/api/v1/opportunities/" + oppId)
                        .with(jwt().jwt(j -> j.subject(creator.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Midnight Funk EP",
                                  "experienceLevel": "INTERMEDIATE",
                                  "collaborationMode": "REMOTE",
                                  "roleRequirements": [
                                    {"musicalRole": "BASSIST", "openPositions": 1}
                                  ]
                                }
                                """))
                .andExpect(status().isConflict());

        // Keeping existing roles, increasing positions, and adding KEYBOARDIST succeeds
        mockMvc.perform(put("/api/v1/opportunities/" + oppId)
                        .with(jwt().jwt(j -> j.subject(creator.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Midnight Funk EP v2",
                                  "experienceLevel": "ADVANCED",
                                  "collaborationMode": "HYBRID",
                                  "roleRequirements": [
                                    {"musicalRole": "BASSIST", "openPositions": 2},
                                    {"musicalRole": "DRUMMER", "openPositions": 2},
                                    {"musicalRole": "KEYBOARDIST", "openPositions": 1}
                                  ]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Midnight Funk EP v2"))
                .andExpect(jsonPath("$.totalOpenPositions").value(5))
                .andExpect(jsonPath("$.roleRequirements.length()").value(3));
    }

    @Test
    void enforcesLazyExpirationOnReadAndBlocksMutations() throws Exception {
        UUID creator = UUID.randomUUID();
        String oppId = createDraft(creator, Instant.now().plus(2, ChronoUnit.DAYS));

        mockMvc.perform(patch("/api/v1/opportunities/" + oppId + "/status")
                        .with(jwt().jwt(j -> j.subject(creator.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "OPEN"}
                                """))
                .andExpect(status().isOk());

        // Simulate deadline passing in the database
        Opportunity opp = opportunityRepository.findById(UUID.fromString(oppId)).orElseThrow();
        opp.setDeadline(Instant.now().minus(1, ChronoUnit.HOURS));
        opportunityRepository.saveAndFlush(opp);

        mockMvc.perform(get("/api/v1/opportunities/" + oppId)
                        .with(jwt().jwt(j -> j.subject(creator.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("EXPIRED"))
                .andExpect(jsonPath("$.expired").value(true));

        mockMvc.perform(patch("/api/v1/opportunities/" + oppId + "/status")
                        .with(jwt().jwt(j -> j.subject(creator.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "CLOSED"}
                                """))
                .andExpect(status().isConflict());
    }

    @Test
    void rejectsDuplicateRolesAndPastDeadline() throws Exception {
        UUID creator = UUID.randomUUID();

        mockMvc.perform(post("/api/v1/opportunities")
                        .with(jwt().jwt(j -> j.subject(creator.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Bad Opp",
                                  "experienceLevel": "BEGINNER",
                                  "collaborationMode": "REMOTE",
                                  "roleRequirements": [
                                    {"musicalRole": "guitarist", "openPositions": 1},
                                    {"musicalRole": "GUITARIST", "openPositions": 2}
                                  ]
                                }
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/opportunities")
                        .with(jwt().jwt(j -> j.subject(creator.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Past Deadline Opp",
                                  "experienceLevel": "BEGINNER",
                                  "collaborationMode": "REMOTE",
                                  "deadline": "2020-01-01T00:00:00Z",
                                  "roleRequirements": [
                                    {"musicalRole": "GUITARIST", "openPositions": 1}
                                  ]
                                }
                                """))
                .andExpect(status().isBadRequest());
    }
}
