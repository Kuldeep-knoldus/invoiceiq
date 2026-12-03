package com.nashtech.invoiceiq.identity.application;

import com.nashtech.invoiceiq.audit.application.AuditFacade;
import com.nashtech.invoiceiq.audit.application.RecordAuditEventCommand;
import com.nashtech.invoiceiq.audit.domain.ActorType;
import com.nashtech.invoiceiq.common.application.ConflictException;
import com.nashtech.invoiceiq.common.application.ForbiddenException;
import com.nashtech.invoiceiq.common.application.TenantContext;
import com.nashtech.invoiceiq.common.domain.AuthenticatedPrincipal;
import com.nashtech.invoiceiq.common.domain.Role;
import com.nashtech.invoiceiq.identity.domain.MembershipStatus;
import com.nashtech.invoiceiq.identity.infrastructure.OrganizationMembershipEntity;
import com.nashtech.invoiceiq.identity.infrastructure.OrganizationMembershipJpaRepository;
import com.nashtech.invoiceiq.organization.application.CreateOrganizationCommand;
import com.nashtech.invoiceiq.organization.application.OrganizationFacade;
import com.nashtech.invoiceiq.organization.application.OrganizationInfo;
import com.nashtech.invoiceiq.organization.domain.OrganizationStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OrganizationManagementService {

    private final OrganizationFacade organizationFacade;
    private final OrganizationMembershipJpaRepository membershipRepository;
    private final AuditFacade auditFacade;

    @Transactional(readOnly = true)
    public List<ManagedOrganizationView> listMyOrganizations() {
        AuthenticatedPrincipal principal = TenantContext.requirePrincipal();
        List<OrganizationMembershipEntity> memberships = membershipRepository
                .findAllByUserIdAndStatusOrderByJoinedAtAsc(principal.userId(), MembershipStatus.ACTIVE);
        if (memberships.isEmpty()) {
            return List.of();
        }
        Map<UUID, OrganizationInfo> orgs = organizationFacade.findAllByIds(
                memberships.stream().map(OrganizationMembershipEntity::getOrganizationId).toList()
        );
        return memberships.stream()
                .map(m -> {
                    OrganizationInfo org = orgs.get(m.getOrganizationId());
                    if (org == null || org.status() == OrganizationStatus.ARCHIVED) {
                        return null;
                    }
                    return toView(org, m.getRoleCode(), m.getOrganizationId().equals(principal.organizationId()));
                })
                .filter(Objects::nonNull)
                .toList();
    }

    @Transactional
    public ManagedOrganizationView createOrganization(
            String name,
            String slug,
            String defaultCountryCode,
            String defaultCurrencyCode,
            String businessTimezone
    ) {
        AuthenticatedPrincipal principal = TenantContext.requirePrincipal();
        OrganizationInfo created = organizationFacade.createOrganization(new CreateOrganizationCommand(
                name, slug, defaultCountryCode, defaultCurrencyCode, businessTimezone
        ));
        membershipRepository.save(new OrganizationMembershipEntity(
                UUID.randomUUID(),
                created.id(),
                principal.userId(),
                Role.ADMIN,
                MembershipStatus.ACTIVE,
                Instant.now()
        ));
        auditFacade.recordEvent(new RecordAuditEventCommand(
                created.id(),
                ActorType.USER,
                principal.userId(),
                "ORGANIZATION_CREATED",
                "ORGANIZATION",
                created.id(),
                null,
                null,
                Map.of("name", created.name(), "slug", created.slug())
        ));
        return toView(created, Role.ADMIN, false);
    }

    @Transactional
    public ManagedOrganizationView updateOrganization(
            UUID organizationId,
            String name,
            String defaultCountryCode,
            String defaultCurrencyCode,
            String businessTimezone
    ) {
        AuthenticatedPrincipal principal = TenantContext.requirePrincipal();
        requireAdminMembership(principal.userId(), organizationId);

        OrganizationInfo updated = organizationFacade.updateOrganization(
                organizationId, name, defaultCountryCode, defaultCurrencyCode, businessTimezone
        );
        auditFacade.recordEvent(new RecordAuditEventCommand(
                organizationId,
                ActorType.USER,
                principal.userId(),
                "ORGANIZATION_UPDATED",
                "ORGANIZATION",
                organizationId,
                null,
                null,
                Map.of(
                        "name", updated.name(),
                        "defaultCountryCode", updated.defaultCountryCode(),
                        "defaultCurrencyCode", updated.defaultCurrencyCode()
                )
        ));
        return toView(updated, Role.ADMIN, organizationId.equals(principal.organizationId()));
    }

    @Transactional
    public void deleteOrganization(UUID organizationId) {
        AuthenticatedPrincipal principal = TenantContext.requirePrincipal();
        requireAdminMembership(principal.userId(), organizationId);
        if (organizationId.equals(principal.organizationId())) {
            throw new ConflictException("Switch to another organization before deleting the active organization");
        }
        organizationFacade.archiveOrganization(organizationId);
        auditFacade.recordEvent(new RecordAuditEventCommand(
                organizationId,
                ActorType.USER,
                principal.userId(),
                "ORGANIZATION_ARCHIVED",
                "ORGANIZATION",
                organizationId,
                null,
                null,
                Map.of("status", OrganizationStatus.ARCHIVED.name())
        ));
    }

    private void requireAdminMembership(UUID userId, UUID organizationId) {
        OrganizationMembershipEntity membership = membershipRepository
                .findByUserIdAndOrganizationIdAndStatus(userId, organizationId, MembershipStatus.ACTIVE)
                .orElseThrow(() -> new ForbiddenException("You do not belong to this organization"));
        if (membership.getRoleCode() != Role.ADMIN) {
            throw new ForbiddenException("ADMIN role is required in this organization");
        }
    }

    private static ManagedOrganizationView toView(OrganizationInfo org, Role role, boolean active) {
        return new ManagedOrganizationView(
                org.id(),
                org.name(),
                org.slug(),
                org.defaultCountryCode(),
                org.defaultCurrencyCode(),
                org.businessTimezone(),
                org.status(),
                role,
                active
        );
    }

    public record ManagedOrganizationView(
            UUID id,
            String name,
            String slug,
            String defaultCountryCode,
            String defaultCurrencyCode,
            String businessTimezone,
            OrganizationStatus status,
            Role role,
            boolean active
    ) {
    }
}
