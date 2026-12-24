package com.jambridge.collaboration.repository;

import com.jambridge.collaboration.entity.Opportunity;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OpportunityRepository extends JpaRepository<Opportunity, UUID>,
        JpaSpecificationExecutor<Opportunity> {

    List<Opportunity> findByCreatorIdOrderByCreatedAtDesc(UUID creatorId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM Opportunity o WHERE o.id = :id")
    Optional<Opportunity> findByIdForUpdate(@Param("id") UUID id);
}
