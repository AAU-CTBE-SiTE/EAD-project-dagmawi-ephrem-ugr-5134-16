package com.jambridge.collaboration.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.jambridge.collaboration.dto.OpportunityResponse;
import com.jambridge.collaboration.dto.OpportunitySearchCriteria;
import com.jambridge.collaboration.dto.RoleRequirementRequest;
import com.jambridge.collaboration.dto.UpsertOpportunityRequest;
import com.jambridge.collaboration.entity.CollaborationMode;
import com.jambridge.collaboration.entity.ExperienceLevel;
import com.jambridge.collaboration.entity.Opportunity;
import com.jambridge.collaboration.entity.OpportunityRoleRequirement;
import com.jambridge.collaboration.entity.OpportunityStatus;
import com.jambridge.collaboration.exception.InvalidStateTransitionException;
import com.jambridge.collaboration.repository.OpportunityRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class OpportunityServiceTest {

    @Mock
    private OpportunityRepository opportunityRepository;

    @InjectMocks
    private OpportunityService opportunityService;

    private static Opportunity buildOpp(UUID owner, OpportunityStatus status, Instant deadline) {
        Opportunity opp = new Opportunity(owner, "Unit Test Gig", ExperienceLevel.INTERMEDIATE, CollaborationMode.REMOTE);
        ReflectionTestUtils.setField(opp, "id", UUID.randomUUID());
        opp.setStatus(status);
        opp.setDeadline(deadline);
        return opp;
    }

    @Test
    void updateStatusRejectsSystemManagedStatuses() {
        UUID owner = UUID.randomUUID();
        UUID oppId = UUID.randomUUID();

        assertThatThrownBy(() -> opportunityService.updateStatus(oppId, owner, OpportunityStatus.FILLED))
                .isInstanceOf(InvalidStateTransitionException.class);
        assertThatThrownBy(() -> opportunityService.updateStatus(oppId, owner, OpportunityStatus.EXPIRED))
                .isInstanceOf(InvalidStateTransitionException.class);
    }

    @Test
    void updateStatusRejectsReopeningFullyFilledPausedOpportunity() {
        UUID owner = UUID.randomUUID();
        Opportunity opp = buildOpp(owner, OpportunityStatus.PAUSED, Instant.now().plus(5, ChronoUnit.DAYS));
        OpportunityRoleRequirement req = new OpportunityRoleRequirement("DRUMMER", 1);
        req.incrementFilledPositions();
        opp.addRoleRequirement(req);

        when(opportunityRepository.findById(opp.getId())).thenReturn(Optional.of(opp));

        assertThatThrownBy(() -> opportunityService.updateStatus(opp.getId(), owner, OpportunityStatus.OPEN))
                .isInstanceOf(InvalidStateTransitionException.class)
                .hasMessageContaining("no remaining open positions");
    }

    @Test
    void updateStatusIsIdempotentForSameCurrentStatus() {
        UUID owner = UUID.randomUUID();
        Opportunity opp = buildOpp(owner, OpportunityStatus.OPEN, Instant.now().plus(5, ChronoUnit.DAYS));
        opp.addRoleRequirement(new OpportunityRoleRequirement("BASSIST", 1));
        when(opportunityRepository.findById(opp.getId())).thenReturn(Optional.of(opp));

        OpportunityResponse response = opportunityService.updateStatus(opp.getId(), owner, OpportunityStatus.OPEN);
        assertThat(response.status()).isEqualTo(OpportunityStatus.OPEN);
    }

    @Test
    void updateOpportunityRejectsShrinkingOpenBelowFilled() {
        UUID owner = UUID.randomUUID();
        Opportunity opp = buildOpp(owner, OpportunityStatus.OPEN, null);
        OpportunityRoleRequirement req = new OpportunityRoleRequirement("GUITARIST", 2);
        req.incrementFilledPositions();
        req.incrementFilledPositions();
        opp.addRoleRequirement(req);

        when(opportunityRepository.findById(opp.getId())).thenReturn(Optional.of(opp));

        UpsertOpportunityRequest request = new UpsertOpportunityRequest(
                "Updated",
                null,
                "Rock",
                ExperienceLevel.INTERMEDIATE,
                CollaborationMode.REMOTE,
                null,
                null,
                null,
                List.of(new RoleRequirementRequest("GUITARIST", 1))
        );

        assertThatThrownBy(() -> opportunityService.updateOpportunity(opp.getId(), owner, request))
                .isInstanceOf(InvalidStateTransitionException.class)
                .hasMessageContaining("cannot be less than filled positions");
    }

    @Test
    @SuppressWarnings("unchecked")
    void searchOpportunitiesClampsBoundsAndSelectsSafeSort() {
        when(opportunityRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(Page.empty());

        OpportunitySearchCriteria criteria = new OpportunitySearchCriteria(
                null, null, null, null, null, null, null, null, false
        );
        opportunityService.searchOpportunities(criteria, -3, 999, "deadline");

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(opportunityRepository).findAll(any(Specification.class), captor.capture());
        Pageable used = captor.getValue();
        assertThat(used.getPageNumber()).isEqualTo(0);
        assertThat(used.getPageSize()).isEqualTo(50);
        assertThat(used.getSort()).isEqualTo(Sort.by(Sort.Order.asc("deadline"), Sort.Order.asc("id")));
    }
}
