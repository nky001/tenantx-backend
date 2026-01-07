package com.example.tenant.task;

import com.example.tenant.audit.AuditService;
import com.example.tenant.notification.NotificationService;
import com.example.tenant.project.Project;
import com.example.tenant.project.ProjectRepository;
import com.example.tenant.security.AuthUser;
import com.example.tenant.user.MembershipRepository;
import com.example.tenant.user.User;
import com.example.tenant.user.UserRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/tasks")
public class TaskController {

    private final TaskRepository taskRepository;
    private final ProjectRepository projectRepository;
    private final MembershipRepository membershipRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;
    private final NotificationService notificationService;

    public TaskController(TaskRepository taskRepository,
                          ProjectRepository projectRepository,
                          MembershipRepository membershipRepository,
                          UserRepository userRepository,
                          AuditService auditService,
                          NotificationService notificationService) {
        this.taskRepository = taskRepository;
        this.projectRepository = projectRepository;
        this.membershipRepository = membershipRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
        this.notificationService = notificationService;
    }

    @PostMapping
    public ResponseEntity<?> createTask(@RequestBody CreateTaskRequest req, @AuthenticationPrincipal AuthUser authUser) {
        UUID userId = authUser.getUserId();
        UUID orgId = authUser.getOrganizationId();

        Project project = projectRepository.findById(req.getProjectId()).orElseThrow(() -> new RuntimeException("project not found"));
        if (!orgId.equals(project.getOrganizationId())) {
            return ResponseEntity.status(403).body("access denied");
        }

        Task task = new Task();
        task.setTitle(req.getTitle());
        task.setDescription(req.getDescription());
        task.setStatus("TODO");
        task.setProject(project);
        task.setOrganizationId(orgId);
        taskRepository.save(task);

        auditService.log(orgId, userId, "TASK_CREATED", "TASK", task.getId(), null, null, null);

        return ResponseEntity.ok(task);
    }

    @GetMapping
    public ResponseEntity<?> getTasks(@RequestParam(required = false) UUID projectId, @AuthenticationPrincipal AuthUser authUser) {
        UUID orgId = authUser.getOrganizationId();
        List<Task> tasks;
        if (projectId != null) {
            Project project = projectRepository.findById(projectId).orElseThrow(() -> new RuntimeException("project not found"));
            if (!orgId.equals(project.getOrganizationId())) {
                return ResponseEntity.status(403).body("access denied");
            }
            tasks = taskRepository.findByProjectIdAndOrganizationId(projectId, orgId);
        } else {
            tasks = taskRepository.findByOrganizationId(orgId);
        }
        return ResponseEntity.ok(tasks);
    }

    @GetMapping("/{taskId}")
    public ResponseEntity<?> getTask(@PathVariable UUID taskId, @AuthenticationPrincipal AuthUser authUser) {
        UUID orgId = authUser.getOrganizationId();
        Task task = taskRepository.findById(taskId).orElseThrow(() -> new RuntimeException("task not found"));
        if (!orgId.equals(task.getOrganizationId())) {
            return ResponseEntity.status(403).body("access denied");
        }
        return ResponseEntity.ok(task);
    }

    @PutMapping("/{taskId}")
    public ResponseEntity<?> updateTask(@PathVariable UUID taskId, @RequestBody UpdateTaskRequest req, @AuthenticationPrincipal AuthUser authUser) {
        UUID userId = authUser.getUserId();
        UUID orgId = authUser.getOrganizationId();

        Task task = taskRepository.findById(taskId).orElseThrow(() -> new RuntimeException("task not found"));
        if (!orgId.equals(task.getOrganizationId())) {
            return ResponseEntity.status(403).body("access denied");
        }

        task.setTitle(req.getTitle());
        task.setDescription(req.getDescription());
        task.setStatus(req.getStatus());
        taskRepository.save(task);

        auditService.log(orgId, userId, "TASK_UPDATED", "TASK", task.getId(), null, null, null);

        return ResponseEntity.ok(task);
    }

    @PatchMapping("/{taskId}/status")
    public ResponseEntity<?> updateTaskStatus(@PathVariable UUID taskId, @RequestBody UpdateTaskStatusRequest req, @AuthenticationPrincipal AuthUser authUser) {
        UUID userId = authUser.getUserId();
        UUID orgId = authUser.getOrganizationId();

        Task task = taskRepository.findById(taskId).orElseThrow(() -> new RuntimeException("task not found"));
        if (!orgId.equals(task.getOrganizationId())) {
            return ResponseEntity.status(403).body("access denied");
        }

        task.setStatus(req.getStatus());
        taskRepository.save(task);

        auditService.log(orgId, userId, "TASK_STATUS_UPDATED", "TASK", task.getId(), null, task.getStatus(), null);

        return ResponseEntity.ok(task);
    }

    @PatchMapping("/{taskId}/complete")
    public ResponseEntity<?> completeTask(@PathVariable UUID taskId, @AuthenticationPrincipal AuthUser authUser) {
        UUID userId = authUser.getUserId();
        UUID orgId = authUser.getOrganizationId();

        if (orgId == null) {
            return ResponseEntity.status(403).body("organization not selected");
        }

        Task task = taskRepository.findById(taskId).orElseThrow(() -> new RuntimeException("task not found"));
        if (!orgId.equals(task.getOrganizationId())) {
            return ResponseEntity.status(403).body("access denied");
        }

        task.setStatus("COMPLETED");
        taskRepository.save(task);

        auditService.log(orgId, userId, "TASK_COMPLETED", "TASK", task.getId(), null, null, null);

        return ResponseEntity.ok(task);
    }

    @PatchMapping("/{taskId}/discontinue")
    public ResponseEntity<?> discontinueTask(@PathVariable UUID taskId, @AuthenticationPrincipal AuthUser authUser) {
        UUID userId = authUser.getUserId();
        UUID orgId = authUser.getOrganizationId();

        if (orgId == null) {
            return ResponseEntity.status(403).body("organization not selected");
        }

        Task task = taskRepository.findById(taskId).orElseThrow(() -> new RuntimeException("task not found"));
        if (!orgId.equals(task.getOrganizationId())) {
            return ResponseEntity.status(403).body("access denied");
        }

        task.setStatus("DISCONTINUED");
        taskRepository.save(task);

        auditService.log(orgId, userId, "TASK_DISCONTINUED", "TASK", task.getId(), null, null, null);

        return ResponseEntity.ok(task);
    }

    @DeleteMapping("/{taskId}")
    public ResponseEntity<?> deleteTask(@PathVariable UUID taskId, @AuthenticationPrincipal AuthUser authUser) {
        UUID userId = authUser.getUserId();
        UUID orgId = authUser.getOrganizationId();
        String role = authUser.getRole();

        if (!"ORG_ADMIN".equals(role) && !"MANAGER".equals(role)) {
            return ResponseEntity.status(403).body("insufficient permissions");
        }

        Task task = taskRepository.findById(taskId).orElseThrow(() -> new RuntimeException("task not found"));
        if (!orgId.equals(task.getOrganizationId())) {
            return ResponseEntity.status(403).body("access denied");
        }

        taskRepository.delete(task);

        auditService.log(orgId, userId, "TASK_DELETED", "TASK", task.getId(), null, null, null);

        return ResponseEntity.ok("task deleted");
    }

    @PatchMapping("/{taskId}/assign")
    public ResponseEntity<?> assignTask(@PathVariable UUID taskId, @RequestBody AssignTaskRequest req, @AuthenticationPrincipal AuthUser authUser) {
        UUID userId = authUser.getUserId();
        UUID orgId = authUser.getOrganizationId();
        String role = authUser.getRole();

        if (!"ORG_ADMIN".equals(role) && !"MANAGER".equals(role)) {
            return ResponseEntity.status(403).body("insufficient permissions");
        }

        Task task = taskRepository.findById(taskId).orElseThrow(() -> new RuntimeException("task not found"));
        if (!orgId.equals(task.getOrganizationId())) {
            return ResponseEntity.status(403).body("access denied");
        }

        User assignee = userRepository.findByEmail(req.getEmail()).orElseThrow(() -> new RuntimeException("user not found"));
        boolean isMember = membershipRepository.findByUserIdAndOrganizationId(assignee.getId(), orgId).isPresent();
        if (!isMember) {
            return ResponseEntity.status(400).body("user is not a member of the organization");
        }

        task.setAssignee(assignee);
        task.setClaimStatus("APPROVED");
        taskRepository.save(task);

        auditService.log(orgId, userId, "TASK_ASSIGNED", "TASK", task.getId(), assignee.getId().toString(), null, null);
        notificationService.sendNotification(authUser, assignee.getEmail(), "You have been assigned to task: " + task.getTitle());

        return ResponseEntity.ok(task);
    }

    @PostMapping("/{taskId}/claim")
    public ResponseEntity<?> claimTask(@PathVariable UUID taskId, @AuthenticationPrincipal AuthUser authUser) {
        UUID userId = authUser.getUserId();
        UUID orgId = authUser.getOrganizationId();

        Task task = taskRepository.findById(taskId).orElseThrow(() -> new RuntimeException("task not found"));
        if (!orgId.equals(task.getOrganizationId())) {
            return ResponseEntity.status(403).body("access denied");
        }

        if (task.getAssignee() != null) {
            return ResponseEntity.status(400).body("task already assigned");
        }

        task.setClaimStatus("PENDING");
        task.setClaimant(userRepository.findById(userId).orElseThrow());
        taskRepository.save(task);

        auditService.log(orgId, userId, "TASK_CLAIM_REQUESTED", "TASK", task.getId(), null, null, null);
        User claimant = task.getClaimant();
        notificationService.sendNotification(authUser, "admin@example.com", "User " + claimant.getEmail() + " requested to claim task: " + task.getTitle());

        return ResponseEntity.ok(task);
    }

    @PostMapping("/{taskId}/approve")
    public ResponseEntity<?> approveClaim(@PathVariable UUID taskId, @AuthenticationPrincipal AuthUser authUser) {
        UUID userId = authUser.getUserId();
        UUID orgId = authUser.getOrganizationId();
        String role = authUser.getRole();

        if (!"ORG_ADMIN".equals(role) && !"MANAGER".equals(role)) {
            return ResponseEntity.status(403).body("insufficient permissions");
        }

        Task task = taskRepository.findById(taskId).orElseThrow(() -> new RuntimeException("task not found"));
        if (!orgId.equals(task.getOrganizationId())) {
            return ResponseEntity.status(403).body("access denied");
        }

        if (!"PENDING".equals(task.getClaimStatus())) {
            return ResponseEntity.status(400).body("no pending claim");
        }

        User claimant = task.getClaimant();
        if (claimant == null) {
            return ResponseEntity.status(400).body("no claimant");
        }
        task.setAssignee(claimant);
        task.setClaimStatus("APPROVED");
        taskRepository.save(task);

        auditService.log(orgId, userId, "TASK_CLAIM_APPROVED", "TASK", task.getId(), claimant.getId().toString(), null, null);
        notificationService.sendNotification(authUser, claimant.getEmail(), "Your claim for task: " + task.getTitle() + " has been approved");

        return ResponseEntity.ok(task);
    }

    @PostMapping("/{taskId}/reject")
    public ResponseEntity<?> rejectClaim(@PathVariable UUID taskId, @AuthenticationPrincipal AuthUser authUser) {
        UUID userId = authUser.getUserId();
        UUID orgId = authUser.getOrganizationId();
        String role = authUser.getRole();

        if (!"ORG_ADMIN".equals(role) && !"MANAGER".equals(role)) {
            return ResponseEntity.status(403).body("insufficient permissions");
        }

        Task task = taskRepository.findById(taskId).orElseThrow(() -> new RuntimeException("task not found"));
        if (!orgId.equals(task.getOrganizationId())) {
            return ResponseEntity.status(403).body("access denied");
        }

        if (!"PENDING".equals(task.getClaimStatus())) {
            return ResponseEntity.status(400).body("no pending claim");
        }

        task.setClaimStatus("REJECTED");
        taskRepository.save(task);

        auditService.log(orgId, userId, "TASK_CLAIM_REJECTED", "TASK", task.getId(), null, null, null);
        User claimant = task.getClaimant();
        if (claimant != null) {
            notificationService.sendNotification(authUser, claimant.getEmail(), "Your claim for task: " + task.getTitle() + " has been rejected");
        }

        return ResponseEntity.ok(task);
    }
}
