package com.jambridge.collaboration.controller;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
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
import com.jambridge.collaboration.repository.OpportunityRepository;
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
class NotificationFlowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private OpportunityRepository opportunityRepository;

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
    void emitsLifecycleNotificationsAndSupportsReadManagement() throws Exception {
        UUID owner = UUID.randomUUID();
        UUID firstMember = UUID.randomUUID();
        UUID secondMember = UUID.randomUUID();
        UUID rejectedUser = UUID.randomUUID();

        Opportunity opp = new Opportunity(owner, "Neo-Soul Session", ExperienceLevel.ADVANCED, CollaborationMode.REMOTE);
        opp.setStatus(OpportunityStatus.OPEN);
        OpportunityRoleRequirement vocalReq = new OpportunityRoleRequirement("VOCALIST", 1);
        OpportunityRoleRequirement drumReq = new OpportunityRoleRequirement("DRUMMER", 1);
        opp.addRoleRequirement(vocalReq);
        opp.addRoleRequirement(drumReq);
        opp = opportunityRepository.saveAndFlush(opp);

        // 1. Submit 3 applications -> owner gets 3 APPLICATION_SUBMITTED notifications
        String firstAppId = apply(opp.getId(), vocalReq.getId(), firstMember);
        String secondAppId = apply(opp.getId(), drumReq.getId(), secondMember);
        String rejectedAppId = apply(opp.getId(), drumReq.getId(), rejectedUser);

        mockMvc.perform(get("/api/v1/notifications/unread-count")
                        .with(jwt().jwt(j -> j.subject(owner.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(3));

        // 2. Withdraw & reject notifications
        mockMvc.perform(post("/api/v1/applications/" + rejectedAppId + "/withdraw")
                        .with(jwt().jwt(j -> j.subject(rejectedUser.toString()))))
                .andExpect(status().isOk());
        String reappliedId = apply(opp.getId(), drumReq.getId(), rejectedUser);
        mockMvc.perform(post("/api/v1/applications/" + reappliedId + "/reject")
                        .with(jwt().jwt(j -> j.subject(owner.toString()))))
                .andExpect(status().isOk());

        // rejectedUser received 1 APPLICATION_REJECTED
        mockMvc.perform(get("/api/v1/notifications")
                        .with(jwt().jwt(j -> j.subject(rejectedUser.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].type").value("APPLICATION_REJECTED"));

        // 3. First accept -> firstMember gets APPLICATION_ACCEPTED, owner gets PROJECT_CREATED
        MvcResult firstAccept = mockMvc.perform(post("/api/v1/applications/" + firstAppId + "/accept")
                        .with(jwt().jwt(j -> j.subject(owner.toString()))))
                .andExpect(status().isOk())
                .andReturn();
        String projectId = objectMapper.readTree(firstAccept.getResponse().getContentAsString())
                .get("projectId").asText();

        // 4. Second accept -> secondMember gets APPLICATION_ACCEPTED; owner & firstMember get MEMBER_JOINED
        mockMvc.perform(post("/api/v1/applications/" + secondAppId + "/accept")
                        .with(jwt().jwt(j -> j.subject(owner.toString()))))
                .andExpect(status().isOk());

        // 5. Task assigned by owner to firstMember -> TASK_ASSIGNED; self-assignment creates NO notification
        mockMvc.perform(post("/api/v1/projects/" + projectId + "/tasks")
                        .with(jwt().jwt(j -> j.subject(owner.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "Record lead vocal", "assigneeId": "%s"}
                                """.formatted(firstMember)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/projects/" + projectId + "/tasks")
                        .with(jwt().jwt(j -> j.subject(owner.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "Owner checklist", "assigneeId": "%s"}
                                """.formatted(owner)))
                .andExpect(status().isCreated());

        // 6. Owner completes project -> members get PROJECT_STATUS_CHANGED (owner does NOT self-notify)
        mockMvc.perform(patch("/api/v1/projects/" + projectId + "/status")
                        .with(jwt().jwt(j -> j.subject(owner.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "COMPLETED"}
                                """))
                .andExpect(status().isOk());

        // firstMember should have 4 unread: ACCEPTED, MEMBER_JOINED, TASK_ASSIGNED, PROJECT_STATUS_CHANGED
        MvcResult firstListResult = mockMvc.perform(get("/api/v1/notifications")
                        .with(jwt().jwt(j -> j.subject(firstMember.toString())))
                        .param("unreadOnly", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andReturn();
        JsonNode firstList = objectMapper.readTree(firstListResult.getResponse().getContentAsString());
        String oneNotificationId = firstList.get(0).get("id").asText();

        // Another user cannot mark firstMember's notification as read (403)
        mockMvc.perform(patch("/api/v1/notifications/" + oneNotificationId + "/read")
                        .with(jwt().jwt(j -> j.subject(secondMember.toString()))))
                .andExpect(status().isForbidden());

        // Mark one read -> unread count drops 4 -> 3
        mockMvc.perform(patch("/api/v1/notifications/" + oneNotificationId + "/read")
                        .with(jwt().jwt(j -> j.subject(firstMember.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.read").value(true));

        mockMvc.perform(get("/api/v1/notifications/unread-count")
                        .with(jwt().jwt(j -> j.subject(firstMember.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(3));

        // Mark all read -> marks remaining 3, unread count becomes 0
        mockMvc.perform(post("/api/v1/notifications/read-all")
                        .with(jwt().jwt(j -> j.subject(firstMember.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.markedRead").value(3));

        mockMvc.perform(get("/api/v1/notifications/unread-count")
                        .with(jwt().jwt(j -> j.subject(firstMember.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(0));
    }
}
