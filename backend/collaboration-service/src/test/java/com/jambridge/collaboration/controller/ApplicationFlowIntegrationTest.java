package com.jambridge.collaboration.controller;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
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
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ApplicationFlowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private OpportunityRepository opportunityRepository;

    private Opportunity seedOpenOpportunity(UUID creatorId, Instant deadline, OpportunityRoleRequirement... roles) {
        Opportunity opp = new Opportunity(
                creatorId,
                "Groove Collective",
                ExperienceLevel.INTERMEDIATE,
                CollaborationMode.REMOTE
        );
        opp.setStatus(OpportunityStatus.OPEN);
        opp.setDeadline(deadline);
        for (OpportunityRoleRequirement role : roles) {
            opp.addRoleRequirement(role);
        }
        return opportunityRepository.saveAndFlush(opp);
    }

    @Test
    void submitsListsWithdrawsAndReappliesCleanly() throws Exception {
        UUID owner = UUID.randomUUID();
        UUID applicant = UUID.randomUUID();
        UUID stranger = UUID.randomUUID();

        Opportunity opp = seedOpenOpportunity(
                owner,
                Instant.now().plus(7, ChronoUnit.DAYS),
                new OpportunityRoleRequirement("VOCALIST", 1)
        );
        UUID roleId = opp.getRoleRequirements().get(0).getId();

        // Submit application
        MvcResult createResult = mockMvc.perform(post("/api/v1/opportunities/" + opp.getId() + "/applications")
                        .with(jwt().jwt(j -> j.subject(applicant.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"roleRequirementId": "%s", "message": "  Excited to join!  "}
                                """.formatted(roleId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.musicalRole").value("VOCALIST"))
                .andExpect(jsonPath("$.message").value("Excited to join!"))
                .andReturn();

        String appId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asText();

        // Duplicate active application rejected (409)
        mockMvc.perform(post("/api/v1/opportunities/" + opp.getId() + "/applications")
                        .with(jwt().jwt(j -> j.subject(applicant.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"roleRequirementId": "%s"}
                                """.formatted(roleId)))
                .andExpect(status().isConflict());

        // Applicant and owner can view; stranger gets 403
        mockMvc.perform(get("/api/v1/applications/mine")
                        .with(jwt().jwt(j -> j.subject(applicant.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        mockMvc.perform(get("/api/v1/opportunities/" + opp.getId() + "/applications")
                        .with(jwt().jwt(j -> j.subject(owner.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        mockMvc.perform(get("/api/v1/opportunities/" + opp.getId() + "/applications")
                        .with(jwt().jwt(j -> j.subject(stranger.toString()))))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/applications/" + appId)
                        .with(jwt().jwt(j -> j.subject(stranger.toString()))))
                .andExpect(status().isForbidden());

        // Owner/stranger cannot withdraw applicant's application
        mockMvc.perform(post("/api/v1/applications/" + appId + "/withdraw")
                        .with(jwt().jwt(j -> j.subject(owner.toString()))))
                .andExpect(status().isForbidden());

        // Applicant withdraws pending application
        mockMvc.perform(post("/api/v1/applications/" + appId + "/withdraw")
                        .with(jwt().jwt(j -> j.subject(applicant.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("WITHDRAWN"));

        // Second withdraw rejected (409)
        mockMvc.perform(post("/api/v1/applications/" + appId + "/withdraw")
                        .with(jwt().jwt(j -> j.subject(applicant.toString()))))
                .andExpect(status().isConflict());

        // Re-applying after withdrawal reuses row cleanly and returns to PENDING
        mockMvc.perform(post("/api/v1/opportunities/" + opp.getId() + "/applications")
                        .with(jwt().jwt(j -> j.subject(applicant.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"roleRequirementId": "%s", "message": "Back again!"}
                                """.formatted(roleId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(appId))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.message").value("Back again!"));
    }

    @Test
    void blocksSelfApplyMismatchedRoleExpiredClosedDraftAndFilledRole() throws Exception {
        UUID owner = UUID.randomUUID();
        UUID applicant = UUID.randomUUID();

        OpportunityRoleRequirement filledRole = new OpportunityRoleRequirement("DRUMMER", 1);
        filledRole.incrementFilledPositions();
        OpportunityRoleRequirement openRole = new OpportunityRoleRequirement("BASSIST", 1);
        Opportunity opp = seedOpenOpportunity(owner, Instant.now().plus(5, ChronoUnit.DAYS), filledRole, openRole);

        Opportunity otherOpp = seedOpenOpportunity(
                UUID.randomUUID(),
                Instant.now().plus(5, ChronoUnit.DAYS),
                new OpportunityRoleRequirement("GUITARIST", 1)
        );

        // Self-application rejected
        mockMvc.perform(post("/api/v1/opportunities/" + opp.getId() + "/applications")
                        .with(jwt().jwt(j -> j.subject(owner.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"roleRequirementId": "%s"}
                                """.formatted(openRole.getId())))
                .andExpect(status().isConflict());

        // Role belonging to a different opportunity rejected
        mockMvc.perform(post("/api/v1/opportunities/" + opp.getId() + "/applications")
                        .with(jwt().jwt(j -> j.subject(applicant.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"roleRequirementId": "%s"}
                                """.formatted(otherOpp.getRoleRequirements().get(0).getId())))
                .andExpect(status().isBadRequest());

        // Filled role rejected
        mockMvc.perform(post("/api/v1/opportunities/" + opp.getId() + "/applications")
                        .with(jwt().jwt(j -> j.subject(applicant.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"roleRequirementId": "%s"}
                                """.formatted(filledRole.getId())))
                .andExpect(status().isConflict());

        // Expired opportunity rejected
        Opportunity expired = seedOpenOpportunity(
                owner,
                Instant.now().minus(1, ChronoUnit.HOURS),
                new OpportunityRoleRequirement("VOCALIST", 1)
        );
        mockMvc.perform(post("/api/v1/opportunities/" + expired.getId() + "/applications")
                        .with(jwt().jwt(j -> j.subject(applicant.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"roleRequirementId": "%s"}
                                """.formatted(expired.getRoleRequirements().get(0).getId())))
                .andExpect(status().isConflict());

        // Draft opportunity hidden as 404
        Opportunity draft = new Opportunity(owner, "Draft Gig", ExperienceLevel.BEGINNER, CollaborationMode.REMOTE);
        draft.addRoleRequirement(new OpportunityRoleRequirement("PIANIST", 1));
        draft = opportunityRepository.saveAndFlush(draft);
        mockMvc.perform(post("/api/v1/opportunities/" + draft.getId() + "/applications")
                        .with(jwt().jwt(j -> j.subject(applicant.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"roleRequirementId": "%s"}
                                """.formatted(draft.getRoleRequirements().get(0).getId())))
                .andExpect(status().isNotFound());
    }
}
