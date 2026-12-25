package com.jambridge.collaboration.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jambridge.collaboration.entity.CollaborationMode;
import com.jambridge.collaboration.entity.ExperienceLevel;
import com.jambridge.collaboration.entity.Opportunity;
import com.jambridge.collaboration.entity.OpportunityRoleRequirement;
import com.jambridge.collaboration.entity.OpportunityStatus;
import com.jambridge.collaboration.entity.ProjectMember;
import com.jambridge.collaboration.entity.ProjectMemberRole;
import com.jambridge.collaboration.repository.OpportunityRepository;
import com.jambridge.collaboration.repository.ProjectMemberRepository;
import com.jambridge.collaboration.repository.ProjectRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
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
class ApplicationDecisionIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private OpportunityRepository opportunityRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private ProjectMemberRepository projectMemberRepository;

    private String apply(UUID opportunityId, UUID roleId, UUID applicantId) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/opportunities/" + opportunityId + "/applications")
                        .with(jwt().jwt(j -> j.subject(applicantId.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"roleRequirementId": "%s"}
                                """.formatted(roleId)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asText();
    }

    @Test
    void firstAcceptCreatesProjectSecondJoinsAndFillsOpportunity() throws Exception {
        UUID owner = UUID.randomUUID();
        UUID vocalist = UUID.randomUUID();
        UUID drummer = UUID.randomUUID();
        UUID rejectedUser = UUID.randomUUID();

        Opportunity opp = new Opportunity(owner, "Jazz Trio", ExperienceLevel.ADVANCED, CollaborationMode.HYBRID);
        opp.setDescription("Live trio sessions");
        opp.setStatus(OpportunityStatus.OPEN);
        opp.setDeadline(Instant.now().plus(14, ChronoUnit.DAYS));
        OpportunityRoleRequirement vocalReq = new OpportunityRoleRequirement("VOCALIST", 1);
        OpportunityRoleRequirement drumReq = new OpportunityRoleRequirement("DRUMMER", 1);
        opp.addRoleRequirement(vocalReq);
        opp.addRoleRequirement(drumReq);
        opp = opportunityRepository.saveAndFlush(opp);

        String vocalAppId = apply(opp.getId(), vocalReq.getId(), vocalist);
        String drumAppId = apply(opp.getId(), drumReq.getId(), drummer);
        String rejectedAppId = apply(opp.getId(), drumReq.getId(), rejectedUser);

        // Non-owner cannot accept or reject
        mockMvc.perform(post("/api/v1/applications/" + vocalAppId + "/accept")
                        .with(jwt().jwt(j -> j.subject(vocalist.toString()))))
                .andExpect(status().isForbidden());

        // First accept auto-creates project and adds OWNER + VOCALIST
        MvcResult firstAccept = mockMvc.perform(post("/api/v1/applications/" + vocalAppId + "/accept")
                        .with(jwt().jwt(j -> j.subject(owner.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectCreated").value(true))
                .andExpect(jsonPath("$.opportunityStatus").value("OPEN"))
                .andExpect(jsonPath("$.application.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.application.decidedBy").value(owner.toString()))
                .andReturn();

        JsonNode firstJson = objectMapper.readTree(firstAccept.getResponse().getContentAsString());
        UUID projectId = UUID.fromString(firstJson.get("projectId").asText());

        // Second accept joins SAME project and auto-marks opportunity FILLED
        mockMvc.perform(post("/api/v1/applications/" + drumAppId + "/accept")
                        .with(jwt().jwt(j -> j.subject(owner.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectCreated").value(false))
                .andExpect(jsonPath("$.projectId").value(projectId.toString()))
                .andExpect(jsonPath("$.opportunityStatus").value("FILLED"));

        // Verify project membership (1 OWNER + 2 MEMBERs)
        List<ProjectMember> members = projectMemberRepository.findByProjectIdOrderByJoinedAtAsc(projectId);
        assertThat(members).hasSize(3);
        assertThat(members.stream().filter(m -> m.getMemberRole() == ProjectMemberRole.OWNER)).hasSize(1);
        assertThat(members.stream().filter(m -> m.getMemberRole() == ProjectMemberRole.MEMBER)).hasSize(2);
        assertThat(projectRepository.findByOpportunityId(opp.getId())).isPresent();

        // Remaining pending application can still be rejected cleanly (even though opportunity is FILLED)
        mockMvc.perform(post("/api/v1/applications/" + rejectedAppId + "/reject")
                        .with(jwt().jwt(j -> j.subject(owner.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.application.status").value("REJECTED"))
                .andExpect(jsonPath("$.projectId").value(projectId.toString()));

        // Already-rejected application cannot be accepted (409)
        mockMvc.perform(post("/api/v1/applications/" + rejectedAppId + "/accept")
                        .with(jwt().jwt(j -> j.subject(owner.toString()))))
                .andExpect(status().isConflict());
    }

    @Test
    void rejectsAcceptingApplicationOnExpiredOpportunity() throws Exception {
        UUID owner = UUID.randomUUID();
        UUID applicant = UUID.randomUUID();

        Opportunity opp = new Opportunity(owner, "Expired Gig", ExperienceLevel.BEGINNER, CollaborationMode.REMOTE);
        opp.setStatus(OpportunityStatus.OPEN);
        opp.setDeadline(Instant.now().plus(2, ChronoUnit.DAYS));
        OpportunityRoleRequirement roleReq = new OpportunityRoleRequirement("GUITARIST", 1);
        opp.addRoleRequirement(roleReq);
        opp = opportunityRepository.saveAndFlush(opp);

        String appId = apply(opp.getId(), roleReq.getId(), applicant);

        opp.setDeadline(Instant.now().minus(1, ChronoUnit.HOURS));
        opportunityRepository.saveAndFlush(opp);

        mockMvc.perform(post("/api/v1/applications/" + appId + "/accept")
                        .with(jwt().jwt(j -> j.subject(owner.toString()))))
                .andExpect(status().isConflict());
    }
}
