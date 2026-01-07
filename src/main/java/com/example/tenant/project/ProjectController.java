package com.example.tenant.project;

import com.example.tenant.audit.AuditService;
import com.example.tenant.security.AuthUser;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/projects")
public class ProjectController {

    private final ProjectRepository projectRepository;
    private final AuditService auditService;

    public ProjectController(ProjectRepository projectRepository,
                             AuditService auditService) {
        this.projectRepository = projectRepository;
        this.auditService = auditService;
    }

    @PostMapping
    public ResponseEntity<?> createProject(@RequestBody CreateProjectRequest req, @AuthenticationPrincipal AuthUser authUser) {
        UUID userId = authUser.getUserId();
        UUID orgId = authUser.getOrganizationId();
        String role = authUser.getRole();

        if (!"ORG_ADMIN".equals(role) && !"MANAGER".equals(role)) {
            return ResponseEntity.status(403).body("insufficient permissions");
        }

        Project project = new Project();
        project.setName(req.getName());
        project.setOrganizationId(orgId);
        projectRepository.save(project);

        auditService.log(orgId, userId, "PROJECT_CREATED", "PROJECT", project.getId(), null, null, null);

        return ResponseEntity.ok(project);
    }

    @GetMapping
    public ResponseEntity<?> getProjects(@AuthenticationPrincipal AuthUser authUser) {
        UUID orgId = authUser.getOrganizationId();
        List<Project> projects = projectRepository.findAllByOrganizationId(orgId);
        return ResponseEntity.ok(projects);
    }

    @GetMapping("/{projectId}")
    public ResponseEntity<?> getProject(@PathVariable UUID projectId, @AuthenticationPrincipal AuthUser authUser) {
        UUID orgId = authUser.getOrganizationId();
        Project project = projectRepository.findById(projectId).orElseThrow(() -> new RuntimeException("project not found"));
        if (!orgId.equals(project.getOrganizationId())) {
            return ResponseEntity.status(403).body("access denied");
        }
        return ResponseEntity.ok(project);
    }

    @PutMapping("/{projectId}")
    public ResponseEntity<?> updateProject(@PathVariable UUID projectId, @RequestBody UpdateProjectRequest req, @AuthenticationPrincipal AuthUser authUser) {
        UUID userId = authUser.getUserId();
        UUID orgId = authUser.getOrganizationId();
        String role = authUser.getRole();

        if (!"ORG_ADMIN".equals(role) && !"MANAGER".equals(role)) {
            return ResponseEntity.status(403).body("insufficient permissions");
        }

        Project project = projectRepository.findById(projectId).orElseThrow(() -> new RuntimeException("project not found"));
        if (!orgId.equals(project.getOrganizationId())) {
            return ResponseEntity.status(403).body("access denied");
        }

        project.setName(req.getName());
        projectRepository.save(project);

        auditService.log(orgId, userId, "PROJECT_UPDATED", "PROJECT", project.getId(), null, null, null);

        return ResponseEntity.ok(project);
    }

    @DeleteMapping("/{projectId}")
    public ResponseEntity<?> deleteProject(@PathVariable UUID projectId, @AuthenticationPrincipal AuthUser authUser) {
        UUID userId = authUser.getUserId();
        UUID orgId = authUser.getOrganizationId();
        String role = authUser.getRole();

        if (!"ORG_ADMIN".equals(role)) {
            return ResponseEntity.status(403).body("only org admin can delete projects");
        }

        Project project = projectRepository.findById(projectId).orElseThrow(() -> new RuntimeException("project not found"));
        if (!orgId.equals(project.getOrganizationId())) {
            return ResponseEntity.status(403).body("access denied");
        }

        projectRepository.delete(project);

        auditService.log(orgId, userId, "PROJECT_DELETED", "PROJECT", project.getId(), null, null, null);

        return ResponseEntity.ok("project deleted");
    }
}