package com.jambridge.collaboration.repository;

import com.jambridge.collaboration.entity.ProjectTask;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectTaskRepository extends JpaRepository<ProjectTask, UUID> {

    List<ProjectTask> findByProjectIdOrderByCreatedAtAsc(UUID projectId);
}
