package com.example.tenant.task;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TaskRepository
        extends JpaRepository<Task, UUID> {

    Optional<Task> findByIdAndOrganizationId(
            UUID id,
            UUID organizationId
    );

    List<Task> findAllByOrganizationId(UUID organizationId);

    List<Task> findByProjectIdAndOrganizationId(UUID projectId, UUID organizationId);

    List<Task> findByOrganizationId(UUID organizationId);
}
