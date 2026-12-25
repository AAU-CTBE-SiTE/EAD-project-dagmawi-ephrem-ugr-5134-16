package com.jambridge.collaboration.service;

import com.jambridge.collaboration.dto.ApplicationDecisionResponse;
import com.jambridge.collaboration.dto.ApplicationResponse;
import com.jambridge.collaboration.dto.SubmitApplicationRequest;
import com.jambridge.collaboration.entity.Application;
import com.jambridge.collaboration.entity.ApplicationStatus;
import com.jambridge.collaboration.entity.NotificationType;
import com.jambridge.collaboration.entity.Opportunity;
import com.jambridge.collaboration.entity.OpportunityRoleRequirement;
import com.jambridge.collaboration.entity.OpportunityStatus;
import com.jambridge.collaboration.entity.Project;
import com.jambridge.collaboration.entity.ProjectMember;
import com.jambridge.collaboration.entity.ProjectMemberRole;
import com.jambridge.collaboration.exception.ForbiddenOperationException;
import com.jambridge.collaboration.exception.InvalidStateTransitionException;
import com.jambridge.collaboration.exception.ResourceNotFoundException;
import com.jambridge.collaboration.repository.ApplicationRepository;
import com.jambridge.collaboration.repository.OpportunityRepository;
import com.jambridge.collaboration.repository.OpportunityRoleRequirementRepository;
import com.jambridge.collaboration.repository.ProjectMemberRepository;
import com.jambridge.collaboration.repository.ProjectRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ApplicationService {

    private final ApplicationRepository applicationRepository;
    private final OpportunityRepository opportunityRepository;
    private final OpportunityRoleRequirementRepository roleRequirementRepository;
    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final NotificationService notificationService;

    public ApplicationService(
            ApplicationRepository applicationRepository,
            OpportunityRepository opportunityRepository,
            OpportunityRoleRequirementRepository roleRequirementRepository,
            ProjectRepository projectRepository,
            ProjectMemberRepository projectMemberRepository,
            NotificationService notificationService
    ) {
        this.applicationRepository = applicationRepository;
        this.opportunityRepository = opportunityRepository;
        this.roleRequirementRepository = roleRequirementRepository;
        this.projectRepository = projectRepository;
        this.projectMemberRepository = projectMemberRepository;
        this.notificationService = notificationService;
    }

    @Transactional
    public ApplicationResponse submitApplication(
            UUID opportunityId,
            UUID applicantId,
            SubmitApplicationRequest request
    ) {
        Opportunity opportunity = opportunityRepository.findById(opportunityId)
                .orElseThrow(() -> new ResourceNotFoundException("Opportunity not found"));

        if (opportunity.getStatus() == OpportunityStatus.DRAFT) {
            throw new ResourceNotFoundException("Opportunity not found");
        }
        if (opportunity.getCreatorId().equals(applicantId)) {
            throw new InvalidStateTransitionException("You cannot apply to your own opportunity");
        }

        OpportunityStatus effective = OpportunityService.effectiveStatus(opportunity, Instant.now());
        if (effective != OpportunityStatus.OPEN) {
            throw new InvalidStateTransitionException(
                    "Cannot apply to an opportunity with status " + effective
            );
        }

        OpportunityRoleRequirement roleReq = roleRequirementRepository.findById(request.roleRequirementId())
                .orElseThrow(() -> new ResourceNotFoundException("Role requirement not found"));
        if (!roleReq.getOpportunity().getId().equals(opportunityId)) {
            // Prevent applying using a roleRequirementId belonging to a different opportunity.
            throw new IllegalArgumentException("Role requirement does not belong to this opportunity");
        }
        if (!roleReq.hasRemainingPositions()) {
            throw new InvalidStateTransitionException(
                    "No remaining positions for role '" + roleReq.getMusicalRole() + "'"
            );
        }

        String cleanedMessage = blankToNull(request.message());
        Optional<Application> existingOpt = applicationRepository
                .findByOpportunityIdAndApplicantId(opportunityId, applicantId);

        Application application;
        if (existingOpt.isPresent()) {
            Application existing = existingOpt.get();
            if (existing.getStatus() == ApplicationStatus.WITHDRAWN) {
                existing.setRoleRequirement(roleReq);
                existing.setMessage(cleanedMessage);
                existing.setStatus(ApplicationStatus.PENDING);
                application = existing;
            } else {
                throw new InvalidStateTransitionException(
                        "You already have a " + existing.getStatus() + " application for this opportunity"
                );
            }
        } else {
            application = applicationRepository.save(
                    new Application(opportunity, roleReq, applicantId, cleanedMessage)
            );
        }
        notificationService.create(
                opportunity.getCreatorId(),
                NotificationType.APPLICATION_SUBMITTED,
                "New application received",
                "A musician applied for " + roleReq.getMusicalRole() + " on \"" + opportunity.getTitle() + "\".",
                "OPPORTUNITY",
                opportunity.getId()
        );
        return toResponse(application);
    }

    @Transactional(readOnly = true)
    public List<ApplicationResponse> listMyApplications(UUID applicantId) {
        return applicationRepository.findByApplicantIdOrderByCreatedAtDesc(applicantId).stream()
                .map(ApplicationService::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ApplicationResponse> listApplicationsForOpportunity(UUID opportunityId, UUID requesterId) {
        Opportunity opportunity = opportunityRepository.findById(opportunityId)
                .orElseThrow(() -> new ResourceNotFoundException("Opportunity not found"));
        if (!opportunity.getCreatorId().equals(requesterId)) {
            throw new ForbiddenOperationException("Only the opportunity creator can view its applications");
        }
        return applicationRepository.findByOpportunityIdOrderByCreatedAtDesc(opportunityId).stream()
                .map(ApplicationService::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public ApplicationResponse getApplicationById(UUID applicationId, UUID requesterId) {
        Application application = applicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found"));
        boolean isApplicant = application.getApplicantId().equals(requesterId);
        boolean isOwner = application.getOpportunity().getCreatorId().equals(requesterId);
        if (!isApplicant && !isOwner) {
            throw new ForbiddenOperationException("You do not have permission to view this application");
        }
        return toResponse(application);
    }

    @Transactional
    public ApplicationResponse withdrawApplication(UUID applicationId, UUID requesterId) {
        Application application = applicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found"));
        if (!application.getApplicantId().equals(requesterId)) {
            throw new ForbiddenOperationException("Only the applicant can withdraw this application");
        }
        if (application.getStatus() != ApplicationStatus.PENDING) {
            throw new InvalidStateTransitionException(
                    "Only PENDING applications can be withdrawn (current status: " + application.getStatus() + ")"
            );
        }
        application.setStatus(ApplicationStatus.WITHDRAWN);
        Opportunity opportunity = application.getOpportunity();
        notificationService.create(
                opportunity.getCreatorId(),
                NotificationType.APPLICATION_WITHDRAWN,
                "Application withdrawn",
                "An applicant withdrew their application for \"" + opportunity.getTitle() + "\".",
                "APPLICATION",
                application.getId()
        );
        return toResponse(application);
    }

    @Transactional
    public ApplicationDecisionResponse acceptApplication(UUID applicationId, UUID ownerId) {
        // 1. Fetch only the scalar opportunityId so the Application entity is NOT cached before locking.
        UUID opportunityId = applicationRepository.findOpportunityIdById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found"));

        // 2. Always lock Opportunity FIRST (consistent lock order prevents deadlocks across roles
        //    and serializes first-accept project creation).
        Opportunity opportunity = opportunityRepository.findByIdForUpdate(opportunityId)
                .orElseThrow(() -> new ResourceNotFoundException("Opportunity not found"));
        if (!opportunity.getCreatorId().equals(ownerId)) {
            throw new ForbiddenOperationException("Only the opportunity creator can accept applications");
        }

        Instant now = Instant.now();
        OpportunityStatus effective = OpportunityService.effectiveStatus(opportunity, now);
        if (effective != OpportunityStatus.OPEN && effective != OpportunityStatus.PAUSED) {
            throw new InvalidStateTransitionException(
                    "Cannot accept applications for an opportunity with status " + effective
            );
        }

        // 3. Load Application fresh AFTER holding the Opportunity lock so we never see stale state.
        Application application = applicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found"));
        if (application.getStatus() != ApplicationStatus.PENDING) {
            throw new InvalidStateTransitionException(
                    "Only PENDING applications can be accepted (current status: " + application.getStatus() + ")"
            );
        }

        // 4. Lock the target role requirement row before checking & incrementing filledPositions.
        OpportunityRoleRequirement roleReq = roleRequirementRepository
                .findByIdForUpdate(application.getRoleRequirement().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Role requirement not found"));
        if (!roleReq.hasRemainingPositions()) {
            throw new InvalidStateTransitionException(
                    "No remaining positions for role '" + roleReq.getMusicalRole() + "'"
            );
        }

        // 5. Commit decision + slot increment + auto-project/membership + FILLED check atomically.
        application.decide(ApplicationStatus.ACCEPTED, ownerId);
        roleReq.incrementFilledPositions();

        Optional<Project> existingProject = projectRepository.findByOpportunityId(opportunity.getId());
        Project project;
        boolean projectCreated;
        if (existingProject.isPresent()) {
            project = existingProject.get();
            projectCreated = false;
        } else {
            project = projectRepository.save(new Project(
                    opportunity,
                    opportunity.getCreatorId(),
                    opportunity.getTitle(),
                    opportunity.getDescription()
            ));
            projectMemberRepository.save(new ProjectMember(
                    project,
                    opportunity.getCreatorId(),
                    ProjectMemberRole.OWNER,
                    null
            ));
            projectCreated = true;
        }

        if (!projectMemberRepository.existsByProjectIdAndUserId(project.getId(), application.getApplicantId())) {
            projectMemberRepository.save(new ProjectMember(
                    project,
                    application.getApplicantId(),
                    ProjectMemberRole.MEMBER,
                    roleReq.getMusicalRole()
            ));
        }

        notificationService.create(
                application.getApplicantId(),
                NotificationType.APPLICATION_ACCEPTED,
                "Application accepted",
                "You were accepted for " + roleReq.getMusicalRole() + " on \"" + opportunity.getTitle() + "\".",
                "PROJECT",
                project.getId()
        );
        if (projectCreated) {
            notificationService.create(
                    opportunity.getCreatorId(),
                    NotificationType.PROJECT_CREATED,
                    "Project workspace created",
                    "Your project \"" + project.getTitle() + "\" is now active.",
                    "PROJECT",
                    project.getId()
            );
        } else {
            for (ProjectMember member : projectMemberRepository.findByProjectIdOrderByJoinedAtAsc(project.getId())) {
                if (!member.getUserId().equals(application.getApplicantId())) {
                    notificationService.create(
                            member.getUserId(),
                            NotificationType.MEMBER_JOINED,
                            "New project member joined",
                            "A new " + roleReq.getMusicalRole() + " joined \"" + project.getTitle() + "\".",
                            "PROJECT",
                            project.getId()
                    );
                }
            }
        }

        List<OpportunityRoleRequirement> allRoles = roleRequirementRepository.findByOpportunityId(opportunity.getId());
        boolean allFilled = !allRoles.isEmpty()
                && allRoles.stream().allMatch(r -> r.getFilledPositions() >= r.getOpenPositions());
        if (allFilled) {
            opportunity.setStatus(OpportunityStatus.FILLED);
        }

        return new ApplicationDecisionResponse(
                toResponse(application),
                project.getId(),
                projectCreated,
                OpportunityService.effectiveStatus(opportunity, now)
        );
    }

    @Transactional
    public ApplicationDecisionResponse rejectApplication(UUID applicationId, UUID ownerId) {
        UUID opportunityId = applicationRepository.findOpportunityIdById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found"));

        Opportunity opportunity = opportunityRepository.findByIdForUpdate(opportunityId)
                .orElseThrow(() -> new ResourceNotFoundException("Opportunity not found"));
        if (!opportunity.getCreatorId().equals(ownerId)) {
            throw new ForbiddenOperationException("Only the opportunity creator can reject applications");
        }

        Application application = applicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found"));
        if (application.getStatus() != ApplicationStatus.PENDING) {
            throw new InvalidStateTransitionException(
                    "Only PENDING applications can be rejected (current status: " + application.getStatus() + ")"
            );
        }

        application.decide(ApplicationStatus.REJECTED, ownerId);
        notificationService.create(
                application.getApplicantId(),
                NotificationType.APPLICATION_REJECTED,
                "Application update",
                "Your application for \"" + opportunity.getTitle() + "\" was not selected.",
                "APPLICATION",
                application.getId()
        );
        UUID existingProjectId = projectRepository.findByOpportunityId(opportunity.getId())
                .map(Project::getId)
                .orElse(null);

        return new ApplicationDecisionResponse(
                toResponse(application),
                existingProjectId,
                false,
                OpportunityService.effectiveStatus(opportunity, Instant.now())
        );
    }

    private static String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public static ApplicationResponse toResponse(Application application) {
        return new ApplicationResponse(
                application.getId(),
                application.getOpportunity().getId(),
                application.getOpportunity().getTitle(),
                application.getRoleRequirement().getId(),
                application.getRoleRequirement().getMusicalRole(),
                application.getApplicantId(),
                application.getMessage(),
                application.getStatus(),
                application.getDecidedBy(),
                application.getDecidedAt(),
                application.getCreatedAt(),
                application.getUpdatedAt()
        );
    }
}
