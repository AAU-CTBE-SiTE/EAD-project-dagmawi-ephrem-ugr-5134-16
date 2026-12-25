package com.jambridge.collaboration.service;

import com.jambridge.collaboration.dto.ProjectMemberResponse;
import com.jambridge.collaboration.dto.ProjectResponse;
import com.jambridge.collaboration.dto.ProjectTaskResponse;
import com.jambridge.collaboration.dto.UpdateProjectRequest;
import com.jambridge.collaboration.dto.UpsertTaskRequest;
import com.jambridge.collaboration.entity.NotificationType;
import com.jambridge.collaboration.entity.Project;
import com.jambridge.collaboration.entity.ProjectMember;
import com.jambridge.collaboration.entity.ProjectMemberRole;
import com.jambridge.collaboration.entity.ProjectStatus;
import com.jambridge.collaboration.entity.ProjectTask;
import com.jambridge.collaboration.entity.ProjectVisibility;
import com.jambridge.collaboration.entity.TaskStatus;
import com.jambridge.collaboration.exception.ForbiddenOperationException;
import com.jambridge.collaboration.exception.InvalidStateTransitionException;
import com.jambridge.collaboration.exception.ResourceNotFoundException;
import com.jambridge.collaboration.repository.ProjectMemberRepository;
import com.jambridge.collaboration.repository.ProjectRepository;
import com.jambridge.collaboration.repository.ProjectTaskRepository;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final ProjectTaskRepository projectTaskRepository;
    private final NotificationService notificationService;

    public ProjectService(
            ProjectRepository projectRepository,
            ProjectMemberRepository projectMemberRepository,
            ProjectTaskRepository projectTaskRepository,
            NotificationService notificationService
    ) {
        this.projectRepository = projectRepository;
        this.projectMemberRepository = projectMemberRepository;
        this.projectTaskRepository = projectTaskRepository;
        this.notificationService = notificationService;
    }

    @Transactional(readOnly = true)
    public List<ProjectResponse> listMyProjects(UUID userId) {
        return projectMemberRepository.findByUserId(userId).stream()
                .map(ProjectMember::getProject)
                .sorted(Comparator.comparing(Project::getCreatedAt).reversed())
                .map(this::toProjectResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public ProjectResponse getProject(UUID projectId, UUID requesterId) {
        Project project = findProjectOrThrow(projectId);
        boolean isMember = projectMemberRepository.existsByProjectIdAndUserId(projectId, requesterId);
        if (!isMember && project.getVisibility() != ProjectVisibility.PUBLIC) {
            // Return 404 for PRIVATE / INVITATION_ONLY projects so non-members cannot probe existence.
            throw new ResourceNotFoundException("Project not found");
        }
        return toProjectResponse(project);
    }

    @Transactional
    public ProjectResponse updateProject(UUID projectId, UUID requesterId, UpdateProjectRequest request) {
        Project project = findProjectOrThrow(projectId);
        requireOwner(project, requesterId);

        project.setTitle(request.title().trim());
        project.setDescription(blankToNull(request.description()));
        project.setVisibility(request.visibility());
        return toProjectResponse(project);
    }

    @Transactional
    public ProjectResponse updateProjectStatus(UUID projectId, UUID requesterId, ProjectStatus targetStatus) {
        Project project = findProjectOrThrow(projectId);
        requireOwner(project, requesterId);

        ProjectStatus current = project.getStatus();
        if (current == targetStatus) {
            return toProjectResponse(project);
        }
        if (current != ProjectStatus.ACTIVE) {
            throw new InvalidStateTransitionException(
                    "Project status " + current + " is terminal and cannot transition to " + targetStatus
            );
        }
        project.setStatus(targetStatus);
        for (ProjectMember member : projectMemberRepository.findByProjectIdOrderByJoinedAtAsc(projectId)) {
            if (!member.getUserId().equals(requesterId)) {
                notificationService.create(
                        member.getUserId(),
                        NotificationType.PROJECT_STATUS_CHANGED,
                        "Project status updated",
                        "\"" + project.getTitle() + "\" is now " + targetStatus + ".",
                        "PROJECT",
                        project.getId()
                );
            }
        }
        return toProjectResponse(project);
    }

    @Transactional
    public ProjectResponse transferOwnership(UUID projectId, UUID currentOwnerId, UUID newOwnerUserId) {
        Project project = findProjectOrThrow(projectId);
        requireOwner(project, currentOwnerId);

        if (currentOwnerId.equals(newOwnerUserId)) {
            throw new InvalidStateTransitionException("You already own this project");
        }

        ProjectMember currentOwnerMembership = projectMemberRepository
                .findByProjectIdAndUserId(projectId, currentOwnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Current owner membership not found"));
        ProjectMember newOwnerMembership = projectMemberRepository
                .findByProjectIdAndUserId(projectId, newOwnerUserId)
                .orElseThrow(() -> new IllegalArgumentException("New owner must already be a member of the project"));

        currentOwnerMembership.setMemberRole(ProjectMemberRole.MEMBER);
        newOwnerMembership.setMemberRole(ProjectMemberRole.OWNER);
        project.setOwnerId(newOwnerUserId);
        return toProjectResponse(project);
    }

    @Transactional
    public void removeMember(UUID projectId, UUID targetUserId, UUID requesterId) {
        Project project = findProjectOrThrow(projectId);
        boolean isOwner = project.getOwnerId().equals(requesterId);
        boolean isSelf = requesterId.equals(targetUserId);

        if (!isOwner && !isSelf) {
            throw new ForbiddenOperationException("Only the project owner can remove another member");
        }
        if (project.getOwnerId().equals(targetUserId)) {
            throw new InvalidStateTransitionException(
                    "The project owner cannot leave or be removed; transfer ownership first"
            );
        }

        ProjectMember membership = projectMemberRepository
                .findByProjectIdAndUserId(projectId, targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Project member not found"));

        projectMemberRepository.delete(membership);
        projectTaskRepository.clearAssigneeForProjectMember(projectId, targetUserId);
    }

    @Transactional(readOnly = true)
    public List<ProjectTaskResponse> listTasks(UUID projectId, UUID requesterId) {
        Project project = findProjectOrThrow(projectId);
        requireMember(project, requesterId);
        return projectTaskRepository.findByProjectIdOrderByCreatedAtAsc(projectId).stream()
                .map(ProjectService::toTaskResponse)
                .toList();
    }

    @Transactional
    public ProjectTaskResponse createTask(UUID projectId, UUID requesterId, UpsertTaskRequest request) {
        Project project = findProjectOrThrow(projectId);
        requireMember(project, requesterId);
        requireActive(project);
        validateAssignee(projectId, request.assigneeId());

        ProjectTask task = projectTaskRepository.save(new ProjectTask(
                project,
                request.title().trim(),
                blankToNull(request.description()),
                request.assigneeId(),
                requesterId
        ));
        if (request.assigneeId() != null && !request.assigneeId().equals(requesterId)) {
            notificationService.create(
                    request.assigneeId(),
                    NotificationType.TASK_ASSIGNED,
                    "New task assigned",
                    "You were assigned \"" + task.getTitle() + "\" in \"" + project.getTitle() + "\".",
                    "TASK",
                    task.getId()
            );
        }
        return toTaskResponse(task);
    }

    @Transactional
    public ProjectTaskResponse updateTask(UUID projectId, UUID taskId, UUID requesterId, UpsertTaskRequest request) {
        Project project = findProjectOrThrow(projectId);
        requireMember(project, requesterId);
        requireActive(project);
        ProjectTask task = findTaskInProjectOrThrow(projectId, taskId);
        validateAssignee(projectId, request.assigneeId());

        UUID previousAssigneeId = task.getAssigneeId();
        task.setTitle(request.title().trim());
        task.setDescription(blankToNull(request.description()));
        task.setAssigneeId(request.assigneeId());
        if (request.assigneeId() != null
                && !request.assigneeId().equals(previousAssigneeId)
                && !request.assigneeId().equals(requesterId)) {
            notificationService.create(
                    request.assigneeId(),
                    NotificationType.TASK_ASSIGNED,
                    "Task assigned to you",
                    "You were assigned \"" + task.getTitle() + "\" in \"" + project.getTitle() + "\".",
                    "TASK",
                    task.getId()
            );
        }
        return toTaskResponse(task);
    }

    @Transactional
    public ProjectTaskResponse updateTaskStatus(
            UUID projectId,
            UUID taskId,
            UUID requesterId,
            TaskStatus targetStatus
    ) {
        Project project = findProjectOrThrow(projectId);
        requireMember(project, requesterId);
        requireActive(project);
        ProjectTask task = findTaskInProjectOrThrow(projectId, taskId);

        task.setStatus(targetStatus);
        return toTaskResponse(task);
    }

    @Transactional
    public void deleteTask(UUID projectId, UUID taskId, UUID requesterId) {
        Project project = findProjectOrThrow(projectId);
        requireMember(project, requesterId);
        requireActive(project);
        ProjectTask task = findTaskInProjectOrThrow(projectId, taskId);

        boolean isOwner = project.getOwnerId().equals(requesterId);
        boolean isCreator = task.getCreatedBy().equals(requesterId);
        if (!isOwner && !isCreator) {
            throw new ForbiddenOperationException("Only the task creator or project owner can delete this task");
        }
        projectTaskRepository.delete(task);
    }

    private Project findProjectOrThrow(UUID projectId) {
        return projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found"));
    }

    private ProjectTask findTaskInProjectOrThrow(UUID projectId, UUID taskId) {
        ProjectTask task = projectTaskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found"));
        if (!task.getProject().getId().equals(projectId)) {
            throw new ResourceNotFoundException("Task not found");
        }
        return task;
    }

    private void requireOwner(Project project, UUID requesterId) {
        boolean isMember = projectMemberRepository.existsByProjectIdAndUserId(project.getId(), requesterId);
        if (!isMember && project.getVisibility() != ProjectVisibility.PUBLIC) {
            throw new ResourceNotFoundException("Project not found");
        }
        if (!project.getOwnerId().equals(requesterId)) {
            throw new ForbiddenOperationException("Only the project owner can perform this action");
        }
    }

    private void requireMember(Project project, UUID requesterId) {
        if (projectMemberRepository.existsByProjectIdAndUserId(project.getId(), requesterId)) {
            return;
        }
        if (project.getVisibility() != ProjectVisibility.PUBLIC) {
            throw new ResourceNotFoundException("Project not found");
        }
        throw new ForbiddenOperationException("Only project members can access project tasks");
    }

    private static void requireActive(Project project) {
        if (project.getStatus() != ProjectStatus.ACTIVE) {
            throw new InvalidStateTransitionException(
                    "Cannot modify tasks when project status is " + project.getStatus()
            );
        }
    }

    private void validateAssignee(UUID projectId, UUID assigneeId) {
        if (assigneeId != null && !projectMemberRepository.existsByProjectIdAndUserId(projectId, assigneeId)) {
            throw new IllegalArgumentException("Task assignee must be a member of the project");
        }
    }

    private static String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private ProjectResponse toProjectResponse(Project project) {
        List<ProjectMemberResponse> members = projectMemberRepository
                .findByProjectIdOrderByJoinedAtAsc(project.getId()).stream()
                .map(m -> new ProjectMemberResponse(
                        m.getId(),
                        m.getUserId(),
                        m.getMemberRole(),
                        m.getMusicalRole(),
                        m.getJoinedAt()
                ))
                .toList();

        List<ProjectTask> tasks = projectTaskRepository.findByProjectIdOrderByCreatedAtAsc(project.getId());
        long completedCount = tasks.stream().filter(t -> t.getStatus() == TaskStatus.DONE).count();

        return new ProjectResponse(
                project.getId(),
                project.getOpportunity().getId(),
                project.getOwnerId(),
                project.getTitle(),
                project.getDescription(),
                project.getVisibility(),
                project.getStatus(),
                members,
                tasks.size(),
                completedCount,
                project.getCreatedAt(),
                project.getUpdatedAt()
        );
    }

    public static ProjectTaskResponse toTaskResponse(ProjectTask task) {
        return new ProjectTaskResponse(
                task.getId(),
                task.getProject().getId(),
                task.getTitle(),
                task.getDescription(),
                task.getStatus(),
                task.getAssigneeId(),
                task.getCreatedBy(),
                task.getCreatedAt(),
                task.getUpdatedAt()
        );
    }
}
