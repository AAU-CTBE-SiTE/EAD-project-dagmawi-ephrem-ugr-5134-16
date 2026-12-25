package com.jambridge.collaboration.repository;

import com.jambridge.collaboration.entity.ProjectTask;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProjectTaskRepository extends JpaRepository<ProjectTask, UUID> {

    List<ProjectTask> findByProjectIdOrderByCreatedAtAsc(UUID projectId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE ProjectTask t SET t.assigneeId = null WHERE t.project.id = :projectId AND t.assigneeId = :userId")
    void clearAssigneeForProjectMember(@Param("projectId") UUID projectId, @Param("userId") UUID userId);
}
