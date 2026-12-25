package com.jambridge.collaboration.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.jambridge.collaboration.dto.UpsertTaskRequest;
import com.jambridge.collaboration.entity.CollaborationMode;
import com.jambridge.collaboration.entity.ExperienceLevel;
import com.jambridge.collaboration.entity.NotificationType;
import com.jambridge.collaboration.entity.Opportunity;
import com.jambridge.collaboration.entity.Project;
import com.jambridge.collaboration.entity.ProjectTask;
import com.jambridge.collaboration.exception.ForbiddenOperationException;
import com.jambridge.collaboration.exception.InvalidStateTransitionException;
import com.jambridge.collaboration.exception.ResourceNotFoundException;
import com.jambridge.collaboration.repository.ProjectMemberRepository;
import com.jambridge.collaboration.repository.ProjectRepository;
import com.jambridge.collaboration.repository.ProjectTaskRepository;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class ProjectServiceTest {

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private ProjectMemberRepository projectMemberRepository;

    @Mock
    private ProjectTaskRepository projectTaskRepository;

    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private ProjectService projectService;

    private static Project buildProject(UUID owner) {
        Opportunity opp = new Opportunity(owner, "Workspace", ExperienceLevel.INTERMEDIATE, CollaborationMode.REMOTE);
        Project project = new Project(opp, owner, "Workspace", null);
        ReflectionTestUtils.setField(project, "id", UUID.randomUUID());
        return project;
    }

    @Test
    void transferOwnershipRejectsTransferToSelf() {
        UUID owner = UUID.randomUUID();
        Project project = buildProject(owner);
        when(projectRepository.findById(project.getId())).thenReturn(Optional.of(project));
        when(projectMemberRepository.existsByProjectIdAndUserId(project.getId(), owner)).thenReturn(true);

        assertThatThrownBy(() -> projectService.transferOwnership(project.getId(), owner, owner))
                .isInstanceOf(InvalidStateTransitionException.class)
                .hasMessageContaining("already own");
    }

    @Test
    void updateTaskNotifiesOnlyWhenAssigneeChangesToAnotherUser() {
        UUID owner = UUID.randomUUID();
        UUID memberA = UUID.randomUUID();
        UUID memberB = UUID.randomUUID();
        Project project = buildProject(owner);
        ProjectTask task = new ProjectTask(project, "Mix track", null, memberA, owner);
        ReflectionTestUtils.setField(task, "id", UUID.randomUUID());

        when(projectRepository.findById(project.getId())).thenReturn(Optional.of(project));
        when(projectMemberRepository.existsByProjectIdAndUserId(project.getId(), owner)).thenReturn(true);
        when(projectMemberRepository.existsByProjectIdAndUserId(project.getId(), memberA)).thenReturn(true);
        when(projectMemberRepository.existsByProjectIdAndUserId(project.getId(), memberB)).thenReturn(true);
        when(projectTaskRepository.findById(task.getId())).thenReturn(Optional.of(task));

        // Same assignee -> no notification
        projectService.updateTask(project.getId(), task.getId(), owner,
                new UpsertTaskRequest("Mix track v2", null, memberA));
        verify(notificationService, never()).create(any(), any(), any(), any(), any(), any());

        // Reassigned to memberB -> emits TASK_ASSIGNED once
        projectService.updateTask(project.getId(), task.getId(), owner,
                new UpsertTaskRequest("Mix track v2", null, memberB));
        verify(notificationService).create(
                eq(memberB), eq(NotificationType.TASK_ASSIGNED), any(), any(), eq("TASK"), eq(task.getId())
        );
    }

    @Test
    void deleteTaskBlocksUnrelatedMemberAndCrossProjectTaskId() {
        UUID owner = UUID.randomUUID();
        UUID creator = UUID.randomUUID();
        UUID otherMember = UUID.randomUUID();
        Project project = buildProject(owner);
        Project otherProject = buildProject(owner);

        ProjectTask task = new ProjectTask(project, "Write chorus", null, null, creator);
        ReflectionTestUtils.setField(task, "id", UUID.randomUUID());

        when(projectRepository.findById(project.getId())).thenReturn(Optional.of(project));
        when(projectRepository.findById(otherProject.getId())).thenReturn(Optional.of(otherProject));
        when(projectMemberRepository.existsByProjectIdAndUserId(project.getId(), otherMember)).thenReturn(true);
        when(projectMemberRepository.existsByProjectIdAndUserId(otherProject.getId(), owner)).thenReturn(true);
        when(projectTaskRepository.findById(task.getId())).thenReturn(Optional.of(task));

        // Another regular member cannot delete someone else's task
        assertThatThrownBy(() -> projectService.deleteTask(project.getId(), task.getId(), otherMember))
                .isInstanceOf(ForbiddenOperationException.class);

        // Task from Project A cannot be deleted via Project B's URL
        assertThatThrownBy(() -> projectService.deleteTask(otherProject.getId(), task.getId(), owner))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
