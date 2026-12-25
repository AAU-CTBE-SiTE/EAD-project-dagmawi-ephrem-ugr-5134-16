package com.jambridge.collaboration.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.jambridge.collaboration.dto.ApplicationDecisionResponse;
import com.jambridge.collaboration.dto.SubmitApplicationRequest;
import com.jambridge.collaboration.entity.Application;
import com.jambridge.collaboration.entity.ApplicationStatus;
import com.jambridge.collaboration.entity.CollaborationMode;
import com.jambridge.collaboration.entity.ExperienceLevel;
import com.jambridge.collaboration.entity.Opportunity;
import com.jambridge.collaboration.entity.OpportunityRoleRequirement;
import com.jambridge.collaboration.entity.OpportunityStatus;
import com.jambridge.collaboration.entity.Project;
import com.jambridge.collaboration.exception.InvalidStateTransitionException;
import com.jambridge.collaboration.repository.ApplicationRepository;
import com.jambridge.collaboration.repository.OpportunityRepository;
import com.jambridge.collaboration.repository.OpportunityRoleRequirementRepository;
import com.jambridge.collaboration.repository.ProjectMemberRepository;
import com.jambridge.collaboration.repository.ProjectRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class ApplicationServiceTest {

    @Mock
    private ApplicationRepository applicationRepository;

    @Mock
    private OpportunityRepository opportunityRepository;

    @Mock
    private OpportunityRoleRequirementRepository roleRequirementRepository;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private ProjectMemberRepository projectMemberRepository;

    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private ApplicationService applicationService;

    @Test
    void submitApplicationRejectsReapplyingAfterRejection() {
        UUID owner = UUID.randomUUID();
        UUID applicant = UUID.randomUUID();
        Opportunity opp = new Opportunity(owner, "Gig", ExperienceLevel.BEGINNER, CollaborationMode.REMOTE);
        ReflectionTestUtils.setField(opp, "id", UUID.randomUUID());
        opp.setStatus(OpportunityStatus.OPEN);
        OpportunityRoleRequirement roleReq = new OpportunityRoleRequirement("VOCALIST", 1);
        ReflectionTestUtils.setField(roleReq, "id", UUID.randomUUID());
        opp.addRoleRequirement(roleReq);

        Application rejected = new Application(opp, roleReq, applicant, "Try again");
        rejected.setStatus(ApplicationStatus.REJECTED);

        when(opportunityRepository.findById(opp.getId())).thenReturn(Optional.of(opp));
        when(roleRequirementRepository.findById(roleReq.getId())).thenReturn(Optional.of(roleReq));
        when(applicationRepository.findByOpportunityIdAndApplicantId(opp.getId(), applicant))
                .thenReturn(Optional.of(rejected));

        assertThatThrownBy(() -> applicationService.submitApplication(
                opp.getId(), applicant, new SubmitApplicationRequest(roleReq.getId(), "Please!")
        ))
                .isInstanceOf(InvalidStateTransitionException.class)
                .hasMessageContaining("REJECTED");
    }

    @Test
    void acceptApplicationAllowsPausedNonExpiredOpportunity() {
        UUID owner = UUID.randomUUID();
        UUID applicant = UUID.randomUUID();
        Opportunity opp = new Opportunity(owner, "Paused Gig", ExperienceLevel.ADVANCED, CollaborationMode.HYBRID);
        ReflectionTestUtils.setField(opp, "id", UUID.randomUUID());
        opp.setStatus(OpportunityStatus.PAUSED);
        opp.setDeadline(Instant.now().plus(7, ChronoUnit.DAYS));

        OpportunityRoleRequirement roleReq = new OpportunityRoleRequirement("SAXOPHONIST", 1);
        ReflectionTestUtils.setField(roleReq, "id", UUID.randomUUID());
        opp.addRoleRequirement(roleReq);

        Application app = new Application(opp, roleReq, applicant, "Hi");
        ReflectionTestUtils.setField(app, "id", UUID.randomUUID());

        when(applicationRepository.findOpportunityIdById(app.getId())).thenReturn(Optional.of(opp.getId()));
        when(opportunityRepository.findByIdForUpdate(opp.getId())).thenReturn(Optional.of(opp));
        when(applicationRepository.findById(app.getId())).thenReturn(Optional.of(app));
        when(roleRequirementRepository.findByIdForUpdate(roleReq.getId())).thenReturn(Optional.of(roleReq));
        when(projectRepository.findByOpportunityId(opp.getId())).thenReturn(Optional.empty());
        when(projectRepository.save(any(Project.class))).thenAnswer(inv -> {
            Project p = inv.getArgument(0);
            ReflectionTestUtils.setField(p, "id", UUID.randomUUID());
            return p;
        });
        when(projectMemberRepository.existsByProjectIdAndUserId(any(), any())).thenReturn(false);
        when(roleRequirementRepository.findByOpportunityId(opp.getId())).thenReturn(List.of(roleReq));

        ApplicationDecisionResponse response = applicationService.acceptApplication(app.getId(), owner);

        assertThat(response.projectCreated()).isTrue();
        assertThat(response.application().status()).isEqualTo(ApplicationStatus.ACCEPTED);
        assertThat(response.opportunityStatus()).isEqualTo(OpportunityStatus.FILLED);
    }

    @Test
    void rejectApplicationBlocksAlreadyAcceptedApplication() {
        UUID owner = UUID.randomUUID();
        Opportunity opp = new Opportunity(owner, "Gig", ExperienceLevel.BEGINNER, CollaborationMode.REMOTE);
        ReflectionTestUtils.setField(opp, "id", UUID.randomUUID());
        OpportunityRoleRequirement roleReq = new OpportunityRoleRequirement("BASSIST", 1);
        Application accepted = new Application(opp, roleReq, UUID.randomUUID(), null);
        ReflectionTestUtils.setField(accepted, "id", UUID.randomUUID());
        accepted.setStatus(ApplicationStatus.ACCEPTED);

        when(applicationRepository.findOpportunityIdById(accepted.getId())).thenReturn(Optional.of(opp.getId()));
        when(opportunityRepository.findByIdForUpdate(opp.getId())).thenReturn(Optional.of(opp));
        when(applicationRepository.findById(accepted.getId())).thenReturn(Optional.of(accepted));

        assertThatThrownBy(() -> applicationService.rejectApplication(accepted.getId(), owner))
                .isInstanceOf(InvalidStateTransitionException.class)
                .hasMessageContaining("ACCEPTED");
    }
}
