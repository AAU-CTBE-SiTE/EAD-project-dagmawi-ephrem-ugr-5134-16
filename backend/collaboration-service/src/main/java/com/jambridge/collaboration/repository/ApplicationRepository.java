package com.jambridge.collaboration.repository;

import com.jambridge.collaboration.entity.Application;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ApplicationRepository extends JpaRepository<Application, UUID> {

    @Query("SELECT a.opportunity.id FROM Application a WHERE a.id = :id")
    Optional<UUID> findOpportunityIdById(@Param("id") UUID id);

    Optional<Application> findByOpportunityIdAndApplicantId(UUID opportunityId, UUID applicantId);

    boolean existsByOpportunityIdAndApplicantId(UUID opportunityId, UUID applicantId);

    List<Application> findByApplicantIdOrderByCreatedAtDesc(UUID applicantId);

    List<Application> findByOpportunityIdOrderByCreatedAtDesc(UUID opportunityId);
}
