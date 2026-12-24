package com.jambridge.collaboration.repository;

import com.jambridge.collaboration.entity.Application;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApplicationRepository extends JpaRepository<Application, UUID> {

    Optional<Application> findByOpportunityIdAndApplicantId(UUID opportunityId, UUID applicantId);

    boolean existsByOpportunityIdAndApplicantId(UUID opportunityId, UUID applicantId);

    List<Application> findByApplicantIdOrderByCreatedAtDesc(UUID applicantId);

    List<Application> findByOpportunityIdOrderByCreatedAtDesc(UUID opportunityId);
}
