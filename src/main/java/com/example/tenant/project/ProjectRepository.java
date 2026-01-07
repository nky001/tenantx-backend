package com.example.tenant.project;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProjectRepository
        extends JpaRepository<Project, UUID> {

    Optional<Project> findByIdAndOrganizationId(
            UUID id,
            UUID organizationId
    );

    List<Project> findAllByOrganizationId(UUID organizationId);
}
