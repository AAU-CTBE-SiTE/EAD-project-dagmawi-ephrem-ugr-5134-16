package com.jambridge.collaboration.service;

import com.jambridge.collaboration.dto.ApplicationResponse;
import com.jambridge.collaboration.dto.SubmitApplicationRequest;
import com.jambridge.collaboration.entity.Application;
import com.jambridge.collaboration.entity.ApplicationStatus;
import com.jambridge.collaboration.entity.Opportunity;
import com.jambridge.collaboration.entity.OpportunityRoleRequirement;
import com.jambridge.collaboration.entity.OpportunityStatus;
import com.jambridge.collaboration.exception.ForbiddenOperationException;
import com.jambridge.collaboration.exception.InvalidStateTransitionException;
import com.jambridge.collaboration.exception.ResourceNotFoundException;
import com.jambridge.collaboration.repository.ApplicationRepository;
import com.jambridge.collaboration.repository.OpportunityRepository;
import com.jambridge.collaboration.repository.OpportunityRoleRequirementRepository;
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

    public ApplicationService(
            ApplicationRepository applicationRepository,
            OpportunityRepository opportunityRepository,
            OpportunityRoleRequirementRepository roleRequirementRepository
    ) {
        this.applicationRepository = applicationRepository;
        this.opportunityRepository = opportunityRepository;
        this.roleRequirementRepository = roleRequirementRepository;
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
        return toResponse(application);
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
