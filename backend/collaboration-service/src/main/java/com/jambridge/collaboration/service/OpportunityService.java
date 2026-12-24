package com.jambridge.collaboration.service;

import com.jambridge.collaboration.dto.OpportunityResponse;
import com.jambridge.collaboration.dto.OpportunitySearchCriteria;
import com.jambridge.collaboration.dto.PagedResponse;
import com.jambridge.collaboration.dto.RoleRequirementRequest;
import com.jambridge.collaboration.dto.RoleRequirementResponse;
import com.jambridge.collaboration.dto.UpsertOpportunityRequest;
import com.jambridge.collaboration.entity.Opportunity;
import com.jambridge.collaboration.entity.OpportunityRoleRequirement;
import com.jambridge.collaboration.entity.OpportunityStatus;
import com.jambridge.collaboration.exception.ForbiddenOperationException;
import com.jambridge.collaboration.exception.InvalidStateTransitionException;
import com.jambridge.collaboration.exception.ResourceNotFoundException;
import com.jambridge.collaboration.repository.OpportunityRepository;
import com.jambridge.collaboration.repository.OpportunitySpecifications;
import java.time.Instant;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OpportunityService {

    private static final int MAX_PAGE_SIZE = 50;

    private final OpportunityRepository opportunityRepository;

    public OpportunityService(OpportunityRepository opportunityRepository) {
        this.opportunityRepository = opportunityRepository;
    }

    @Transactional
    public OpportunityResponse createOpportunity(UUID creatorId, UpsertOpportunityRequest request) {
        Instant now = Instant.now();
        validateFutureDeadline(request.deadline(), now);
        Map<String, Integer> requestedRoles = normalizeRoleRequirements(request.roleRequirements());

        Opportunity opportunity = new Opportunity(
                creatorId,
                request.title().trim(),
                request.experienceLevel(),
                request.collaborationMode()
        );
        applyMetadata(opportunity, request);
        opportunity.setStatus(OpportunityStatus.DRAFT);

        for (Map.Entry<String, Integer> entry : requestedRoles.entrySet()) {
            opportunity.addRoleRequirement(new OpportunityRoleRequirement(entry.getKey(), entry.getValue()));
        }

        Opportunity saved = opportunityRepository.save(opportunity);
        return toResponse(saved, now);
    }

    @Transactional(readOnly = true)
    public List<OpportunityResponse> listMyOpportunities(UUID creatorId) {
        Instant now = Instant.now();
        return opportunityRepository.findByCreatorIdOrderByCreatedAtDesc(creatorId).stream()
                .map(opp -> toResponse(opp, now))
                .toList();
    }

    @Transactional(readOnly = true)
    public PagedResponse<OpportunityResponse> searchOpportunities(
            OpportunitySearchCriteria criteria,
            int page,
            int size,
            String sortBy
    ) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        Pageable pageable = PageRequest.of(safePage, safeSize, resolveSort(sortBy));
        Instant now = Instant.now();

        Page<OpportunityResponse> results = opportunityRepository
                .findAll(OpportunitySpecifications.matching(criteria, now), pageable)
                .map(opp -> toResponse(opp, now));
        return PagedResponse.from(results);
    }

    private static Sort resolveSort(String sortBy) {
        if ("deadline".equalsIgnoreCase(sortBy)) {
            return Sort.by(Sort.Order.asc("deadline"), Sort.Order.asc("id"));
        }
        if ("title".equalsIgnoreCase(sortBy)) {
            return Sort.by(Sort.Order.asc("title").ignoreCase(), Sort.Order.asc("id"));
        }
        return Sort.by(Sort.Order.desc("createdAt"), Sort.Order.asc("id"));
    }

    @Transactional(readOnly = true)
    public OpportunityResponse getOpportunityById(UUID opportunityId, UUID requesterId) {
        Opportunity opportunity = findOrThrow(opportunityId);
        boolean isOwner = opportunity.getCreatorId().equals(requesterId);
        if (!isOwner && opportunity.getStatus() == OpportunityStatus.DRAFT) {
            // Return 404 (not 403) so unpublished drafts are indistinguishable from missing records.
            throw new ResourceNotFoundException("Opportunity not found");
        }
        return toResponse(opportunity, Instant.now());
    }

    @Transactional
    public OpportunityResponse updateOpportunity(
            UUID opportunityId,
            UUID requesterId,
            UpsertOpportunityRequest request
    ) {
        Opportunity opportunity = findOrThrow(opportunityId);
        requireOwner(opportunity, requesterId);

        Instant now = Instant.now();
        OpportunityStatus effective = effectiveStatus(opportunity, now);
        if (effective == OpportunityStatus.CLOSED
                || effective == OpportunityStatus.EXPIRED
                || effective == OpportunityStatus.FILLED) {
            throw new InvalidStateTransitionException(
                    "Cannot edit an opportunity with status " + effective
            );
        }

        validateFutureDeadline(request.deadline(), now);
        Map<String, Integer> requestedRoles = normalizeRoleRequirements(request.roleRequirements());

        opportunity.setTitle(request.title().trim());
        opportunity.setExperienceLevel(request.experienceLevel());
        opportunity.setCollaborationMode(request.collaborationMode());
        applyMetadata(opportunity, request);

        updateRoleRequirements(opportunity, requestedRoles, effective);
        return toResponse(opportunity, now);
    }

    @Transactional
    public OpportunityResponse updateStatus(
            UUID opportunityId,
            UUID requesterId,
            OpportunityStatus targetStatus
    ) {
        if (targetStatus == OpportunityStatus.FILLED || targetStatus == OpportunityStatus.EXPIRED) {
            throw new InvalidStateTransitionException(
                    "Status " + targetStatus + " is managed automatically by the platform"
            );
        }

        Opportunity opportunity = findOrThrow(opportunityId);
        requireOwner(opportunity, requesterId);

        Instant now = Instant.now();
        OpportunityStatus current = effectiveStatus(opportunity, now);
        if (current == targetStatus) {
            return toResponse(opportunity, now);
        }

        validateTransition(opportunity, current, targetStatus, now);
        opportunity.setStatus(targetStatus);
        return toResponse(opportunity, now);
    }

    private void validateTransition(
            Opportunity opportunity,
            OpportunityStatus current,
            OpportunityStatus target,
            Instant now
    ) {
        boolean allowed = switch (current) {
            case DRAFT -> target == OpportunityStatus.OPEN || target == OpportunityStatus.CLOSED;
            case OPEN -> target == OpportunityStatus.PAUSED || target == OpportunityStatus.CLOSED;
            case PAUSED -> target == OpportunityStatus.OPEN || target == OpportunityStatus.CLOSED;
            case FILLED -> target == OpportunityStatus.CLOSED;
            case CLOSED, EXPIRED -> false;
        };

        if (!allowed) {
            throw new InvalidStateTransitionException(
                    "Cannot transition opportunity from " + current + " to " + target
            );
        }

        if (target == OpportunityStatus.OPEN) {
            if (opportunity.getDeadline() != null && !opportunity.getDeadline().isAfter(now)) {
                throw new InvalidStateTransitionException(
                        "Cannot open an opportunity whose deadline has already passed"
                );
            }
            if (opportunity.isFullyFilled()) {
                throw new InvalidStateTransitionException(
                        "Cannot reopen an opportunity with no remaining open positions"
                );
            }
        }
    }

    private void updateRoleRequirements(
            Opportunity opportunity,
            Map<String, Integer> requestedRoles,
            OpportunityStatus currentStatus
    ) {
        Map<String, OpportunityRoleRequirement> existingByRole = new LinkedHashMap<>();
        for (OpportunityRoleRequirement req : opportunity.getRoleRequirements()) {
            existingByRole.put(req.getMusicalRole(), req);
        }

        if (currentStatus == OpportunityStatus.DRAFT) {
            // Drafts have no applications yet, so unused roles can be removed freely.
            opportunity.getRoleRequirements().removeIf(req -> !requestedRoles.containsKey(req.getMusicalRole()));
        } else {
            // Published opportunities preserve existing role rows so application FKs stay intact.
            for (String existingRole : existingByRole.keySet()) {
                if (!requestedRoles.containsKey(existingRole)) {
                    throw new InvalidStateTransitionException(
                            "Cannot remove role requirement '" + existingRole
                                    + "' after an opportunity has been published"
                    );
                }
            }
        }

        for (Map.Entry<String, Integer> entry : requestedRoles.entrySet()) {
            String role = entry.getKey();
            int openPositions = entry.getValue();
            OpportunityRoleRequirement existing = existingByRole.get(role);
            if (existing != null) {
                if (openPositions < existing.getFilledPositions()) {
                    throw new InvalidStateTransitionException(
                            "Open positions for role '" + role + "' cannot be less than filled positions ("
                                    + existing.getFilledPositions() + ")"
                    );
                }
                existing.setOpenPositions(openPositions);
            } else {
                opportunity.addRoleRequirement(new OpportunityRoleRequirement(role, openPositions));
            }
        }
    }

    private Opportunity findOrThrow(UUID opportunityId) {
        return opportunityRepository.findById(opportunityId)
                .orElseThrow(() -> new ResourceNotFoundException("Opportunity not found"));
    }

    private static void requireOwner(Opportunity opportunity, UUID requesterId) {
        if (!opportunity.getCreatorId().equals(requesterId)) {
            throw new ForbiddenOperationException("Only the opportunity creator can modify this opportunity");
        }
    }

    private static void validateFutureDeadline(Instant deadline, Instant now) {
        if (deadline != null && !deadline.isAfter(now)) {
            throw new IllegalArgumentException("Deadline must be in the future");
        }
    }

    private static Map<String, Integer> normalizeRoleRequirements(List<RoleRequirementRequest> requests) {
        Map<String, Integer> result = new LinkedHashMap<>();
        for (RoleRequirementRequest req : requests) {
            String normalizedRole = req.musicalRole().trim().toUpperCase(Locale.ROOT);
            if (result.containsKey(normalizedRole)) {
                throw new IllegalArgumentException("Duplicate musical role requirement: " + normalizedRole);
            }
            result.put(normalizedRole, req.openPositions());
        }
        return result;
    }

    private static void applyMetadata(Opportunity opportunity, UpsertOpportunityRequest request) {
        opportunity.setDescription(blankToNull(request.description()));
        opportunity.setGenre(blankToNull(request.genre()));
        opportunity.setCity(blankToNull(request.city()));
        opportunity.setCountry(blankToNull(request.country()));
        opportunity.setDeadline(request.deadline());
    }

    private static String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public static OpportunityStatus effectiveStatus(Opportunity opportunity, Instant now) {
        OpportunityStatus stored = opportunity.getStatus();
        if ((stored == OpportunityStatus.OPEN || stored == OpportunityStatus.PAUSED)
                && opportunity.isExpiredAt(now)) {
            return OpportunityStatus.EXPIRED;
        }
        return stored;
    }

    public static OpportunityResponse toResponse(Opportunity opportunity, Instant now) {
        OpportunityStatus effective = effectiveStatus(opportunity, now);
        List<RoleRequirementResponse> roles = opportunity.getRoleRequirements().stream()
                .sorted(Comparator.comparing(OpportunityRoleRequirement::getMusicalRole))
                .map(r -> new RoleRequirementResponse(
                        r.getId(),
                        r.getMusicalRole(),
                        r.getOpenPositions(),
                        r.getFilledPositions(),
                        r.getRemainingPositions()
                ))
                .toList();

        int totalOpen = roles.stream().mapToInt(RoleRequirementResponse::openPositions).sum();
        int totalFilled = roles.stream().mapToInt(RoleRequirementResponse::filledPositions).sum();
        return new OpportunityResponse(
                opportunity.getId(),
                opportunity.getCreatorId(),
                opportunity.getTitle(),
                opportunity.getDescription(),
                opportunity.getGenre(),
                opportunity.getExperienceLevel(),
                opportunity.getCollaborationMode(),
                opportunity.getCity(),
                opportunity.getCountry(),
                effective,
                effective == OpportunityStatus.EXPIRED,
                opportunity.getDeadline(),
                totalOpen,
                totalFilled,
                Math.max(totalOpen - totalFilled, 0),
                roles,
                opportunity.getCreatedAt(),
                opportunity.getUpdatedAt()
        );
    }
}
