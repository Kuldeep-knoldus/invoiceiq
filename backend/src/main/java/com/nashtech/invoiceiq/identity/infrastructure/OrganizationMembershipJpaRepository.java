package com.nashtech.invoiceiq.identity.infrastructure;

import com.nashtech.invoiceiq.identity.domain.MembershipStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrganizationMembershipJpaRepository extends JpaRepository<OrganizationMembershipEntity, UUID> {

    List<OrganizationMembershipEntity> findAllByUserIdAndStatusOrderByJoinedAtAsc(
            UUID userId,
            MembershipStatus status
    );

    Optional<OrganizationMembershipEntity> findByUserIdAndOrganizationIdAndStatus(
            UUID userId,
            UUID organizationId,
            MembershipStatus status
    );

    List<OrganizationMembershipEntity> findAllByOrganizationIdOrderByJoinedAtAsc(UUID organizationId);

    Optional<OrganizationMembershipEntity> findByOrganizationIdAndUserId(UUID organizationId, UUID userId);
}
