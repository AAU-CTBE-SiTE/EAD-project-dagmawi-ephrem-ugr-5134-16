package com.jambridge.collaboration.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.jambridge.collaboration.entity.Application;
import com.jambridge.collaboration.entity.ApplicationStatus;
import com.jambridge.collaboration.entity.CollaborationMode;
import com.jambridge.collaboration.entity.ExperienceLevel;
import com.jambridge.collaboration.entity.Notification;
import com.jambridge.collaboration.entity.NotificationType;
import com.jambridge.collaboration.entity.Opportunity;
import com.jambridge.collaboration.entity.OpportunityRoleRequirement;
import com.jambridge.collaboration.entity.OpportunityStatus;
import com.jambridge.collaboration.entity.Project;
import com.jambridge.collaboration.entity.ProjectMember;
import com.jambridge.collaboration.entity.ProjectMemberRole;
import com.jambridge.collaboration.entity.ProjectTask;
import com.jambridge.collaboration.entity.TaskStatus;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class CollaborationSchemaIntegrationTest {

    @Autowired
    private OpportunityRepository opportunityRepository;

    @Autowired
    private ApplicationRepository applicationRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private ProjectMemberRepository projectMemberRepository;

    @Autowired
    private ProjectTaskRepository projectTaskRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private EntityManager entityManager;

    private Opportunity createSavedOpportunity(UUID creatorId) {
        Opportunity opp = new Opportunity(
                creatorId,
                "Indie Synth EP",
                ExperienceLevel.INTERMEDIATE,
                CollaborationMode.REMOTE
        );
        opp.setGenre("Synthpop");
        opp.setStatus(OpportunityStatus.OPEN);
        opp.setDeadline(Instant.now().plus(14, ChronoUnit.DAYS));
        opp.addRoleRequirement(new OpportunityRoleRequirement("VOCALIST", 1));
        opp.addRoleRequirement(new OpportunityRoleRequirement("GUITARIST", 2));
        return opportunityRepository.saveAndFlush(opp);
    }

    @Test
    void persistsFullCollaborationLifecycleGraph() {
        UUID creatorId = UUID.randomUUID();
        UUID applicantId = UUID.randomUUID();

        Opportunity opp = createSavedOpportunity(creatorId);
        OpportunityRoleRequirement vocalistReq = opp.getRoleRequirements().get(0);

        Application app = applicationRepository.saveAndFlush(
                new Application(opp, vocalistReq, applicantId, "Would love to sing on this EP!")
        );
        assertThat(app.getStatus()).isEqualTo(ApplicationStatus.PENDING);

        Project project = projectRepository.saveAndFlush(
                new Project(opp, creatorId, "Indie Synth EP Workspace", "Let's record track 1")
        );
        projectMemberRepository.saveAndFlush(
                new ProjectMember(project, creatorId, ProjectMemberRole.OWNER, "PRODUCER")
        );
        projectMemberRepository.saveAndFlush(
                new ProjectMember(project, applicantId, ProjectMemberRole.MEMBER, "VOCALIST")
        );

        ProjectTask task = projectTaskRepository.saveAndFlush(
                new ProjectTask(project, "Record demo vocals", "Chorus + verse 1", applicantId, creatorId)
        );
        assertThat(task.getStatus()).isEqualTo(TaskStatus.TODO);

        Notification notification = notificationRepository.saveAndFlush(
                new Notification(
                        applicantId,
                        NotificationType.APPLICATION_ACCEPTED,
                        "Application accepted",
                        "Welcome to Indie Synth EP!",
                        "PROJECT",
                        project.getId()
                )
        );

        assertThat(projectMemberRepository.findByProjectIdOrderByJoinedAtAsc(project.getId())).hasSize(2);
        assertThat(projectTaskRepository.findByProjectIdOrderByCreatedAtAsc(project.getId())).hasSize(1);
        assertThat(notificationRepository.countByRecipientIdAndReadFalse(applicantId)).isEqualTo(1);
        notification.markRead();
        notificationRepository.saveAndFlush(notification);
        assertThat(notificationRepository.countByRecipientIdAndReadFalse(applicantId)).isZero();
    }

    @Test
    void preventsDuplicateApplicationAndDuplicateProject() {
        UUID creatorId = UUID.randomUUID();
        UUID applicantId = UUID.randomUUID();

        Opportunity opp = createSavedOpportunity(creatorId);
        OpportunityRoleRequirement roleReq = opp.getRoleRequirements().get(0);

        applicationRepository.saveAndFlush(new Application(opp, roleReq, applicantId, "First"));
        assertThatThrownBy(() ->
                applicationRepository.saveAndFlush(new Application(opp, roleReq, applicantId, "Duplicate"))
        ).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void preventsSecondProjectForSameOpportunity() {
        UUID creatorId = UUID.randomUUID();
        Opportunity opp = createSavedOpportunity(creatorId);

        projectRepository.saveAndFlush(new Project(opp, creatorId, "Project 1", null));
        assertThatThrownBy(() ->
                projectRepository.saveAndFlush(new Project(opp, creatorId, "Project 2", null))
        ).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void databaseCheckConstraintPreventsOverfillingPositions() {
        UUID creatorId = UUID.randomUUID();
        Opportunity opp = createSavedOpportunity(creatorId);
        UUID reqId = opp.getRoleRequirements().get(0).getId();

        assertThatThrownBy(() -> {
            entityManager.createNativeQuery(
                            "UPDATE opportunity_role_requirements SET filled_positions = 2 WHERE id = :id"
                    )
                    .setParameter("id", reqId)
                    .executeUpdate();
            entityManager.flush();
        }).isInstanceOf(org.hibernate.exception.ConstraintViolationException.class)
                .hasMessageContaining("chk_opp_role_filled_bounds");
    }
}
