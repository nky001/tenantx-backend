package com.example.tenant.organization;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PendingInviteRepository extends JpaRepository<PendingInvite, UUID> {
    List<PendingInvite> findByOrganizationId(UUID organizationId);
    Optional<PendingInvite> findByOrganizationIdAndEmail(UUID organizationId, String email);
    boolean existsByOrganizationIdAndEmail(UUID organizationId, String email);
    List<PendingInvite> findByEmail(String email);
    Optional<PendingInvite> findByInviteToken(String inviteToken);
}