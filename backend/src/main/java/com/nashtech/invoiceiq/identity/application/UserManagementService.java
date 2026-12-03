package com.nashtech.invoiceiq.identity.application;

import com.nashtech.invoiceiq.common.application.ConflictException;
import com.nashtech.invoiceiq.common.application.ResourceNotFoundException;
import com.nashtech.invoiceiq.common.application.TenantContext;
import com.nashtech.invoiceiq.common.domain.AuthenticatedPrincipal;
import com.nashtech.invoiceiq.common.domain.Role;
import com.nashtech.invoiceiq.identity.domain.MembershipStatus;
import com.nashtech.invoiceiq.identity.domain.UserStatus;
import com.nashtech.invoiceiq.identity.infrastructure.OrganizationMembershipEntity;
import com.nashtech.invoiceiq.identity.infrastructure.OrganizationMembershipJpaRepository;
import com.nashtech.invoiceiq.identity.infrastructure.UserAccountEntity;
import com.nashtech.invoiceiq.identity.infrastructure.UserAccountJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserManagementService {

    private final UserAccountJpaRepository userRepository;
    private final OrganizationMembershipJpaRepository membershipRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional(readOnly = true)
    public List<OrganizationUserView> listOrganizationUsers() {
        UUID organizationId = TenantContext.requireOrganizationId();
        List<OrganizationMembershipEntity> memberships =
                membershipRepository.findAllByOrganizationIdOrderByJoinedAtAsc(organizationId);
        if (memberships.isEmpty()) {
            return List.of();
        }

        List<UUID> userIds = memberships.stream().map(OrganizationMembershipEntity::getUserId).toList();
        Map<UUID, UserAccountEntity> usersById = userRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(UserAccountEntity::getId, Function.identity()));

        return memberships.stream()
                .map(m -> toView(m, usersById.get(m.getUserId())))
                .toList();
    }

    @Transactional
    public OrganizationUserView addUserToOrganization(
            String email,
            String displayName,
            String rawPassword,
            Role role
    ) {
        UUID organizationId = TenantContext.requireOrganizationId();
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        Instant now = Instant.now();

        UserAccountEntity user = userRepository.findByEmailNormalized(normalizedEmail)
                .orElseGet(() -> userRepository.save(new UserAccountEntity(
                        UUID.randomUUID(),
                        normalizedEmail,
                        displayName.trim(),
                        passwordEncoder.encode(rawPassword),
                        "LOCAL",
                        UserStatus.ACTIVE,
                        now
                )));

        if (membershipRepository.findByOrganizationIdAndUserId(organizationId, user.getId()).isPresent()) {
            throw new ConflictException("User is already a member of this organization");
        }

        OrganizationMembershipEntity membership = membershipRepository.save(new OrganizationMembershipEntity(
                UUID.randomUUID(),
                organizationId,
                user.getId(),
                role,
                MembershipStatus.ACTIVE,
                now
        ));
        return toView(membership, user);
    }

    @Transactional
    public OrganizationUserView updateUserRole(UUID targetUserId, Role newRole) {
        AuthenticatedPrincipal principal = TenantContext.requirePrincipal();
        UUID organizationId = principal.organizationId();

        OrganizationMembershipEntity membership = membershipRepository
                .findByOrganizationIdAndUserId(organizationId, targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Organization member not found"));

        if (membership.getRoleCode() == Role.ADMIN && newRole != Role.ADMIN) {
            long adminCount = membershipRepository.findAllByOrganizationIdOrderByJoinedAtAsc(organizationId).stream()
                    .filter(m -> m.getStatus() == MembershipStatus.ACTIVE && m.getRoleCode() == Role.ADMIN)
                    .count();
            if (adminCount <= 1) {
                throw new ConflictException("Cannot demote the last active ADMIN in the organization");
            }
        }

        membership.updateRole(newRole);
        OrganizationMembershipEntity saved = membershipRepository.save(membership);
        UserAccountEntity user = userRepository.findById(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found"));
        return toView(saved, user);
    }

    private static OrganizationUserView toView(OrganizationMembershipEntity membership, UserAccountEntity user) {
        return new OrganizationUserView(
                membership.getUserId(),
                user != null ? user.getEmailNormalized() : "",
                user != null ? user.getDisplayName() : "",
                membership.getRoleCode(),
                membership.getStatus(),
                membership.getJoinedAt()
        );
    }

    public record OrganizationUserView(
            UUID userId,
            String email,
            String displayName,
            Role role,
            MembershipStatus status,
            Instant joinedAt
    ) {
    }
}
