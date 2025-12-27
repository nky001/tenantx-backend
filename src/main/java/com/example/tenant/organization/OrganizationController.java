package com.example.tenant.organization;

import com.example.tenant.audit.AuditService;
import com.example.tenant.auth.EmailService;
import com.example.tenant.security.AuthUser;
import com.example.tenant.security.TokenProvider;
import com.example.tenant.user.Membership;
import com.example.tenant.user.MembershipRepository;
import com.example.tenant.user.User;
import com.example.tenant.user.UserRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/organizations")
public class OrganizationController {

    private final OrganizationRepository organizationRepository;
    private final MembershipRepository membershipRepository;
    private final UserRepository userRepository;
    private final PendingInviteRepository pendingInviteRepository;
    private final AuditService auditService;
    private final EmailService emailService;
    private final TokenProvider tokenProvider;

    public OrganizationController(OrganizationRepository organizationRepository,
                                  MembershipRepository membershipRepository,
                                  UserRepository userRepository,
                                  PendingInviteRepository pendingInviteRepository,
                                  AuditService auditService,
                                  EmailService emailService,
                                  TokenProvider tokenProvider) {
        this.organizationRepository = organizationRepository;
        this.membershipRepository = membershipRepository;
        this.userRepository = userRepository;
        this.pendingInviteRepository = pendingInviteRepository;
        this.auditService = auditService;
        this.emailService = emailService;
        this.tokenProvider = tokenProvider;
    }

    @PostMapping
    @Transactional
    public ResponseEntity<?> createOrganization(@RequestBody CreateOrganizationRequest req, @AuthenticationPrincipal AuthUser authUser) {
        UUID userId = authUser.getUserId();

        Organization org = new Organization();
        org.setName(req.getName());
        try {
            organizationRepository.save(org);
        } catch (Exception e) {
            if (e.getMessage().contains("duplicate key") || e.getMessage().contains("unique constraint")) {
                return ResponseEntity.status(409).body("Organization with this name already exists");
            }
            throw e;
        }

        Membership membership = new Membership();
        membership.setId(UUID.randomUUID());
        membership.setUserId(userId);
        membership.setOrganizationId(org.getId());
        membership.setRole("ORG_ADMIN");
        membershipRepository.save(membership);

        auditService.log(org.getId(), userId, "ORGANIZATION_CREATED", "ORGANIZATION", org.getId(), null, null, null);

        return ResponseEntity.ok(org);
    }

    @GetMapping
    public ResponseEntity<?> getUserOrganizations(@AuthenticationPrincipal AuthUser authUser) {
        UUID userId = authUser.getUserId();
        List<Membership> memberships = membershipRepository.findByUserId(userId);
        List<Organization> orgs = memberships.stream()
                .map(m -> organizationRepository.findById(m.getOrganizationId()).orElse(null))
                .filter(o -> o != null)
                .collect(Collectors.toList());
        return ResponseEntity.ok(orgs);
    }

    @PostMapping("/switch")
    public ResponseEntity<?> switchOrganization(@RequestBody SwitchOrganizationRequest req, @AuthenticationPrincipal AuthUser authUser) {
        UUID userId = authUser.getUserId();
        UUID orgId = req.getOrganizationId();
        
        Membership membership = membershipRepository.findByUserIdAndOrganizationId(userId, orgId).orElse(null);
        if (membership == null) {
            return ResponseEntity.status(403).body("User is not a member of this organization");
        }
        
        String accessToken = tokenProvider.createAccessToken(userId, orgId, membership.getRole());
        String refreshToken = tokenProvider.createRefreshToken(userId);
        
        return ResponseEntity.ok(new SwitchOrganizationResponse(accessToken, refreshToken, membership.getRole()));
    }

    @PutMapping("/{orgId}")
    public ResponseEntity<?> updateOrganization(@PathVariable UUID orgId, @RequestBody CreateOrganizationRequest req, @AuthenticationPrincipal AuthUser authUser) {
        UUID userId = authUser.getUserId();
        String role = getUserRoleInOrg(userId, orgId);
        if (!"ORG_ADMIN".equals(role)) {
            return ResponseEntity.status(403).body("only org admin can update organization");
        }

        Organization org = organizationRepository.findById(orgId).orElseThrow(() -> new RuntimeException("org not found"));
        org.setName(req.getName());
        organizationRepository.save(org);

        auditService.log(orgId, userId, "ORGANIZATION_UPDATED", "ORGANIZATION", orgId, null, null, null);

        return ResponseEntity.ok(org);
    }

    @DeleteMapping("/{orgId}")
    public ResponseEntity<?> deleteOrganization(@PathVariable UUID orgId, @AuthenticationPrincipal AuthUser authUser) {
        UUID userId = authUser.getUserId();
        String role = getUserRoleInOrg(userId, orgId);
        if (!"ORG_ADMIN".equals(role)) {
            return ResponseEntity.status(403).body("only org admin can delete organization");
        }

        Organization org = organizationRepository.findById(orgId).orElseThrow(() -> new RuntimeException("org not found"));
        organizationRepository.delete(org);

        auditService.log(orgId, userId, "ORGANIZATION_DELETED", "ORGANIZATION", orgId, null, null, null);

        return ResponseEntity.ok("organization deleted");
    }

    @GetMapping("/{orgId}/members")
    public ResponseEntity<?> getOrganizationMembers(@PathVariable UUID orgId, @AuthenticationPrincipal AuthUser authUser) {
        UUID userId = authUser.getUserId();
        String role = getUserRoleInOrg(userId, orgId);
        if (role == null) {
            return ResponseEntity.status(403).body("access denied");
        }

        List<Membership> memberships = membershipRepository.findByOrganizationId(orgId);
        List<MemberResponse> members = memberships.stream()
                .map(m -> {
                    User user = userRepository.findById(m.getUserId()).orElse(null);
                    if (user == null) return null;
                    return new MemberResponse(user.getId(), user.getEmail(), m.getRole());
                })
                .filter(m -> m != null)
                .collect(Collectors.toList());
        return ResponseEntity.ok(members);
    }

    @PostMapping("/{orgId}/invite")
    @Transactional
    public ResponseEntity<?> inviteUser(@PathVariable UUID orgId, @RequestBody InviteUserRequest req, @AuthenticationPrincipal AuthUser authUser) {
        UUID userId = authUser.getUserId();
        String role = getUserRoleInOrg(userId, orgId);
        if (!"ORG_ADMIN".equals(role) && !"MANAGER".equals(role)) {
            return ResponseEntity.status(403).body("only org admin or manager can invite users");
        }

        if (pendingInviteRepository.existsByOrganizationIdAndEmail(orgId, req.getEmail())) {
            return ResponseEntity.badRequest().body("invitation already sent");
        }

        User invitedUser = userRepository.findByEmail(req.getEmail()).orElse(null);
        if (invitedUser != null) {
            if (membershipRepository.findByUserIdAndOrganizationId(invitedUser.getId(), orgId).isPresent()) {
                return ResponseEntity.badRequest().body("user already member");
            }
        }

        String inviteToken = generateInviteToken();
        
        PendingInvite pendingInvite = new PendingInvite();
        pendingInvite.setOrganizationId(orgId);
        pendingInvite.setEmail(req.getEmail());
        pendingInvite.setRole(req.getRole() != null ? req.getRole() : "MEMBER");
        pendingInvite.setInvitedBy(userId);
        pendingInvite.setInviteToken(inviteToken);
        pendingInviteRepository.save(pendingInvite);

        auditService.log(orgId, userId, "INVITATION_SENT", "PENDING_INVITE", pendingInvite.getId(), null, null, null);

        emailService.sendInvitationEmailWithToken(req.getEmail(), orgId, inviteToken);

        return ResponseEntity.ok("invitation sent");
    }

    @GetMapping("/{orgId}/pending-invites")
    public ResponseEntity<?> getPendingInvites(@PathVariable UUID orgId, @AuthenticationPrincipal AuthUser authUser) {
        UUID userId = authUser.getUserId();
        String role = getUserRoleInOrg(userId, orgId);
        if (!"ORG_ADMIN".equals(role) && !"MANAGER".equals(role)) {
            return ResponseEntity.status(403).body("only org admin or manager can view pending invites");
        }

        List<PendingInvite> invites = pendingInviteRepository.findByOrganizationId(orgId);
        return ResponseEntity.ok(invites);
    }

    @DeleteMapping("/{orgId}/pending-invites/{inviteId}")
    public ResponseEntity<?> revokeInvite(@PathVariable UUID orgId, @PathVariable UUID inviteId, @AuthenticationPrincipal AuthUser authUser) {
        UUID userId = authUser.getUserId();
        String role = getUserRoleInOrg(userId, orgId);
        if (!"ORG_ADMIN".equals(role) && !"MANAGER".equals(role)) {
            return ResponseEntity.status(403).body("only org admin or manager can revoke invites");
        }

        PendingInvite invite = pendingInviteRepository.findById(inviteId).orElse(null);
        if (invite == null || !invite.getOrganizationId().equals(orgId)) {
            return ResponseEntity.badRequest().body("invite not found");
        }

        pendingInviteRepository.delete(invite);

        auditService.log(orgId, userId, "INVITATION_REVOKED", "PENDING_INVITE", inviteId, null, null, null);

        return ResponseEntity.ok("invitation revoked");
    }

    @PutMapping("/{orgId}/members/{userId}/role")
    public ResponseEntity<?> changeMemberRole(@PathVariable UUID orgId, @PathVariable UUID userId, @RequestBody ChangeRoleRequest req, @AuthenticationPrincipal AuthUser authUser) {
        UUID currentUserId = authUser.getUserId();
        String currentRole = getUserRoleInOrg(currentUserId, orgId);
        if (!"ORG_ADMIN".equals(currentRole) && !"MANAGER".equals(currentRole)) {
            return ResponseEntity.status(403).body("only org admin or manager can change roles");
        }

        if (currentUserId.equals(userId) && "ORG_ADMIN".equals(currentRole)) {
            return ResponseEntity.status(403).body("organization owner cannot change their own role");
        }

        Membership membership = membershipRepository.findByUserIdAndOrganizationId(userId, orgId).orElse(null);
        if (membership == null) {
            return ResponseEntity.badRequest().body("user not member");
        }

        membership.setRole(req.getRole());
        membershipRepository.save(membership);

        auditService.log(orgId, currentUserId, "MEMBER_ROLE_CHANGED", "MEMBERSHIP", membership.getId(), null, null, null);

        return ResponseEntity.ok("role updated");
    }

    @DeleteMapping("/{orgId}/members/{userId}")
    public ResponseEntity<?> removeMember(@PathVariable UUID orgId, @PathVariable UUID userId, @AuthenticationPrincipal AuthUser authUser) {
        UUID currentUserId = authUser.getUserId();
        String currentRole = getUserRoleInOrg(currentUserId, orgId);
        if (!"ORG_ADMIN".equals(currentRole) && !"MANAGER".equals(currentRole)) {
            return ResponseEntity.status(403).body("only org admin or manager can remove members");
        }

        if (currentUserId.equals(userId)) {
            return ResponseEntity.status(403).body("cannot remove yourself from organization");
        }

        Membership membership = membershipRepository.findByUserIdAndOrganizationId(userId, orgId).orElse(null);
        if (membership == null) {
            return ResponseEntity.badRequest().body("user not member");
        }

        membershipRepository.delete(membership);

        auditService.log(orgId, currentUserId, "MEMBER_REMOVED", "MEMBERSHIP", membership.getId(), null, null, null);

        return ResponseEntity.ok("member removed");
    }

    private String getUserRoleInOrg(UUID userId, UUID orgId) {
        return membershipRepository.findByUserIdAndOrganizationId(userId, orgId)
                .map(Membership::getRole)
                .orElse(null);
    }

    private String generateInviteToken() {
        SecureRandom random = new SecureRandom();
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    @PostMapping("/accept-invite")
    @Transactional
    public ResponseEntity<?> acceptInvite(@RequestParam String token) {
        PendingInvite invite = pendingInviteRepository.findByInviteToken(token).orElse(null);
        if (invite == null) {
            return ResponseEntity.badRequest().body("invalid or expired invitation token");
        }
        
        User user = userRepository.findByEmail(invite.getEmail()).orElse(null);
        if (user == null) {
            return ResponseEntity.badRequest().body("user account not found for this invitation email");
        }
        
        if (membershipRepository.findByUserIdAndOrganizationId(user.getId(), invite.getOrganizationId()).isPresent()) {
            pendingInviteRepository.delete(invite);
            return ResponseEntity.badRequest().body("already a member of this organization");
        }
        
        Membership membership = new Membership();
        membership.setId(UUID.randomUUID());
        membership.setUserId(user.getId());
        membership.setOrganizationId(invite.getOrganizationId());
        membership.setRole(invite.getRole());
        membershipRepository.save(membership);
        
        pendingInviteRepository.delete(invite);
        
        auditService.log(invite.getOrganizationId(), user.getId(), "INVITE_ACCEPTED", "MEMBERSHIP", membership.getId(), null, null, null);
        
        Organization org = organizationRepository.findById(invite.getOrganizationId()).orElse(null);
        return ResponseEntity.ok(org);
    }
}