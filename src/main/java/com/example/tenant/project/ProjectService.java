package com.example.tenant.project;

import com.example.tenant.common.TenantContext;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public class ProjectService {

    private final ProjectRepository projectRepository;

    public ProjectService(ProjectRepository projectRepository) {
        this.projectRepository = projectRepository;
    }

    public Project createProject(String name) {
        Project project = new Project();
        project.setOrganizationId(TenantContext.getTenantId());
        project.setName(name);

        return projectRepository.save(project);
    }

    public Project getProject(UUID projectId) {
        return projectRepository
                .findByIdAndOrganizationId(
                        projectId,
                        TenantContext.getTenantId()
                )
                .orElseThrow(() -> new RuntimeException("Project not found"));
    }

    public List<Project> listProjects() {
        return projectRepository
                .findAllByOrganizationId(
                        TenantContext.getTenantId()
                );
    }
}
