package com.jambridge.collaboration.controller;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jambridge.collaboration.entity.CollaborationMode;
import com.jambridge.collaboration.entity.ExperienceLevel;
import com.jambridge.collaboration.entity.Opportunity;
import com.jambridge.collaboration.entity.OpportunityRoleRequirement;
import com.jambridge.collaboration.entity.OpportunityStatus;
import com.jambridge.collaboration.entity.Project;
import com.jambridge.collaboration.entity.ProjectMember;
import com.jambridge.collaboration.entity.ProjectMemberRole;
import com.jambridge.collaboration.repository.OpportunityRepository;
import com.jambridge.collaboration.repository.ProjectMemberRepository;
import com.jambridge.collaboration.repository.ProjectRepository;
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
class ProjectWorkspaceIntegrationTest {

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

    private record SeededProject(UUID id, UUID ownerId, UUID memberId) {
    }

    private SeededProject seedProject() {
        UUID owner = UUID.randomUUID();
        UUID member = UUID.randomUUID();

        Opportunity opp = new Opportunity(owner, "Synth Collective", ExperienceLevel.ADVANCED, CollaborationMode.REMOTE);
        opp.setStatus(OpportunityStatus.OPEN);
        opp.addRoleRequirement(new OpportunityRoleRequirement("DRUMMER", 1));
        opp = opportunityRepository.saveAndFlush(opp);

        Project project = projectRepository.saveAndFlush(
                new Project(opp, owner, "Synth Collective Workspace", "Initial workspace")
        );
        projectMemberRepository.saveAndFlush(
                new ProjectMember(project, owner, ProjectMemberRole.OWNER, null)
        );
        projectMemberRepository.saveAndFlush(
                new ProjectMember(project, member, ProjectMemberRole.MEMBER, "DRUMMER")
        );
        return new SeededProject(project.getId(), owner, member);
    }

    @Test
    void enforcesVisibilityForPrivatePublicAndInvitationOnlyProjects() throws Exception {
        SeededProject seeded = seedProject();
        UUID stranger = UUID.randomUUID();

        // Default is PRIVATE -> stranger gets 404 on both project and tasks
        mockMvc.perform(get("/api/v1/projects/" + seeded.id())
                        .with(jwt().jwt(j -> j.subject(stranger.toString()))))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/projects/" + seeded.id() + "/tasks")
                        .with(jwt().jwt(j -> j.subject(stranger.toString()))))
                .andExpect(status().isNotFound());

        // Member sees it in /mine
        mockMvc.perform(get("/api/v1/projects/mine")
                        .with(jwt().jwt(j -> j.subject(seeded.memberId().toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].members.length()").value(2));

        // Non-owner member cannot update project visibility (403)
        mockMvc.perform(put("/api/v1/projects/" + seeded.id())
                        .with(jwt().jwt(j -> j.subject(seeded.memberId().toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "Hijacked", "visibility": "PUBLIC"}
                                """))
                .andExpect(status().isForbidden());

        // Owner switches to PUBLIC -> stranger can view project, but NOT tasks (403)
        mockMvc.perform(put("/api/v1/projects/" + seeded.id())
                        .with(jwt().jwt(j -> j.subject(seeded.ownerId().toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "Public Synth Collective", "description": "Open overview", "visibility": "PUBLIC"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.visibility").value("PUBLIC"));

        mockMvc.perform(get("/api/v1/projects/" + seeded.id())
                        .with(jwt().jwt(j -> j.subject(stranger.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Public Synth Collective"));

        mockMvc.perform(get("/api/v1/projects/" + seeded.id() + "/tasks")
                        .with(jwt().jwt(j -> j.subject(stranger.toString()))))
                .andExpect(status().isForbidden());

        // INVITATION_ONLY hides project from non-members (404)
        mockMvc.perform(put("/api/v1/projects/" + seeded.id())
                        .with(jwt().jwt(j -> j.subject(seeded.ownerId().toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "Invite Only", "visibility": "INVITATION_ONLY"}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/projects/" + seeded.id())
                        .with(jwt().jwt(j -> j.subject(stranger.toString()))))
                .andExpect(status().isNotFound());
    }

    @Test
    void managesTasksLifecycleAndClearsAssigneeWhenMemberLeaves() throws Exception {
        SeededProject seeded = seedProject();
        UUID stranger = UUID.randomUUID();

        // Assigning a task to a non-member is rejected (400)
        mockMvc.perform(post("/api/v1/projects/" + seeded.id() + "/tasks")
                        .with(jwt().jwt(j -> j.subject(seeded.ownerId().toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "Mix drums", "assigneeId": "%s"}
                                """.formatted(stranger)))
                .andExpect(status().isBadRequest());

        // Member creates a task assigned to themselves
        MvcResult taskResult = mockMvc.perform(post("/api/v1/projects/" + seeded.id() + "/tasks")
                        .with(jwt().jwt(j -> j.subject(seeded.memberId().toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "Track snare", "description": "Vintage kit", "assigneeId": "%s"}
                                """.formatted(seeded.memberId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("TODO"))
                .andReturn();
        String taskId = objectMapper.readTree(taskResult.getResponse().getContentAsString()).get("id").asText();

        // Advance task status -> DONE and confirm completedTaskCount updates
        mockMvc.perform(patch("/api/v1/projects/" + seeded.id() + "/tasks/" + taskId + "/status")
                        .with(jwt().jwt(j -> j.subject(seeded.memberId().toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "DONE"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DONE"));

        mockMvc.perform(get("/api/v1/projects/" + seeded.id())
                        .with(jwt().jwt(j -> j.subject(seeded.ownerId().toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.taskCount").value(1))
                .andExpect(jsonPath("$.completedTaskCount").value(1));

        // Member leaves -> assigned task is unassigned automatically
        mockMvc.perform(delete("/api/v1/projects/" + seeded.id() + "/members/" + seeded.memberId())
                        .with(jwt().jwt(j -> j.subject(seeded.memberId().toString()))))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/projects/" + seeded.id() + "/tasks")
                        .with(jwt().jwt(j -> j.subject(seeded.ownerId().toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].assigneeId").doesNotExist());

        // Complete project -> terminal, blocks new tasks (409) and reopening (409)
        mockMvc.perform(patch("/api/v1/projects/" + seeded.id() + "/status")
                        .with(jwt().jwt(j -> j.subject(seeded.ownerId().toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "COMPLETED"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        mockMvc.perform(post("/api/v1/projects/" + seeded.id() + "/tasks")
                        .with(jwt().jwt(j -> j.subject(seeded.ownerId().toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "Too late"}
                                """))
                .andExpect(status().isConflict());

        mockMvc.perform(patch("/api/v1/projects/" + seeded.id() + "/status")
                        .with(jwt().jwt(j -> j.subject(seeded.ownerId().toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "ACTIVE"}
                                """))
                .andExpect(status().isConflict());
    }

    @Test
    void transfersOwnershipAndPreventsOwnerFromLeavingWithoutTransfer() throws Exception {
        SeededProject seeded = seedProject();

        // Owner cannot leave directly (409)
        mockMvc.perform(delete("/api/v1/projects/" + seeded.id() + "/members/" + seeded.ownerId())
                        .with(jwt().jwt(j -> j.subject(seeded.ownerId().toString()))))
                .andExpect(status().isConflict());

        // Cannot transfer ownership to non-member (400)
        mockMvc.perform(post("/api/v1/projects/" + seeded.id() + "/transfer-ownership")
                        .with(jwt().jwt(j -> j.subject(seeded.ownerId().toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"newOwnerUserId": "%s"}
                                """.formatted(UUID.randomUUID())))
                .andExpect(status().isBadRequest());

        // Transfer ownership to existing member -> succeeds, roles swap cleanly
        mockMvc.perform(post("/api/v1/projects/" + seeded.id() + "/transfer-ownership")
                        .with(jwt().jwt(j -> j.subject(seeded.ownerId().toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"newOwnerUserId": "%s"}
                                """.formatted(seeded.memberId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ownerId").value(seeded.memberId().toString()));

        // Former owner is now a regular MEMBER and can leave cleanly
        mockMvc.perform(delete("/api/v1/projects/" + seeded.id() + "/members/" + seeded.ownerId())
                        .with(jwt().jwt(j -> j.subject(seeded.ownerId().toString()))))
                .andExpect(status().isNoContent());
    }
}
