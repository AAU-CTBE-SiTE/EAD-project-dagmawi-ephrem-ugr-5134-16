package com.jambridge.collaboration.repository;

import com.jambridge.collaboration.entity.OpportunityRoleRequirement;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OpportunityRoleRequirementRepository extends JpaRepository<OpportunityRoleRequirement, UUID> {

    List<OpportunityRoleRequirement> findByOpportunityId(UUID opportunityId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM OpportunityRoleRequirement r WHERE r.id = :id")
    Optional<OpportunityRoleRequirement> findByIdForUpdate(@Param("id") UUID id);
}
