package com.jambridge.collaboration.controller;

import com.jambridge.collaboration.dto.ProjectResponse;
import com.jambridge.collaboration.dto.ProjectTaskResponse;
import com.jambridge.collaboration.dto.TransferOwnershipRequest;
import com.jambridge.collaboration.dto.UpdateProjectRequest;
import com.jambridge.collaboration.dto.UpdateProjectStatusRequest;
import com.jambridge.collaboration.dto.UpdateTaskStatusRequest;
import com.jambridge.collaboration.dto.UpsertTaskRequest;
import com.jambridge.collaboration.service.ProjectService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/projects")
public class ProjectController {

    private final ProjectService projectService;

    public ProjectController(ProjectService projectService) {
        this.projectService = projectService;
    }

    @GetMapping("/mine")
    public ResponseEntity<List<ProjectResponse>> listMyProjects(@AuthenticationPrincipal Jwt jwt) {
        UUID userId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok(projectService.listMyProjects(userId));
    }

    @GetMapping("/{projectId}")
    public ResponseEntity<ProjectResponse> getProject(
            @PathVariable UUID projectId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        UUID requesterId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok(projectService.getProject(projectId, requesterId));
    }

    @PutMapping("/{projectId}")
    public ResponseEntity<ProjectResponse> updateProject(
            @PathVariable UUID projectId,
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody UpdateProjectRequest request
    ) {
        UUID requesterId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok(projectService.updateProject(projectId, requesterId, request));
    }

    @PatchMapping("/{projectId}/status")
    public ResponseEntity<ProjectResponse> updateProjectStatus(
            @PathVariable UUID projectId,
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody UpdateProjectStatusRequest request
    ) {
        UUID requesterId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok(projectService.updateProjectStatus(projectId, requesterId, request.status()));
    }

    @PostMapping("/{projectId}/transfer-ownership")
    public ResponseEntity<ProjectResponse> transferOwnership(
            @PathVariable UUID projectId,
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody TransferOwnershipRequest request
    ) {
        UUID currentOwnerId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok(
                projectService.transferOwnership(projectId, currentOwnerId, request.newOwnerUserId())
        );
    }

    @DeleteMapping("/{projectId}/members/{userId}")
    public ResponseEntity<Void> removeMember(
            @PathVariable UUID projectId,
            @PathVariable UUID userId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        UUID requesterId = UUID.fromString(jwt.getSubject());
        projectService.removeMember(projectId, userId, requesterId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{projectId}/tasks")
    public ResponseEntity<List<ProjectTaskResponse>> listTasks(
            @PathVariable UUID projectId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        UUID requesterId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok(projectService.listTasks(projectId, requesterId));
    }

    @PostMapping("/{projectId}/tasks")
    public ResponseEntity<ProjectTaskResponse> createTask(
            @PathVariable UUID projectId,
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody UpsertTaskRequest request
    ) {
        UUID requesterId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(projectService.createTask(projectId, requesterId, request));
    }

    @PutMapping("/{projectId}/tasks/{taskId}")
    public ResponseEntity<ProjectTaskResponse> updateTask(
            @PathVariable UUID projectId,
            @PathVariable UUID taskId,
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody UpsertTaskRequest request
    ) {
        UUID requesterId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok(projectService.updateTask(projectId, taskId, requesterId, request));
    }

    @PatchMapping("/{projectId}/tasks/{taskId}/status")
    public ResponseEntity<ProjectTaskResponse> updateTaskStatus(
            @PathVariable UUID projectId,
            @PathVariable UUID taskId,
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody UpdateTaskStatusRequest request
    ) {
        UUID requesterId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok(projectService.updateTaskStatus(projectId, taskId, requesterId, request.status()));
    }

    @DeleteMapping("/{projectId}/tasks/{taskId}")
    public ResponseEntity<Void> deleteTask(
            @PathVariable UUID projectId,
            @PathVariable UUID taskId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        UUID requesterId = UUID.fromString(jwt.getSubject());
        projectService.deleteTask(projectId, taskId, requesterId);
        return ResponseEntity.noContent().build();
    }
}
