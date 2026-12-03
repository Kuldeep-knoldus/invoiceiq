package com.nashtech.invoiceiq.notification.infrastructure;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface NotificationJpaRepository extends JpaRepository<NotificationEntity, UUID> {

    Page<NotificationEntity> findAllByOrganizationIdAndRecipientUserIdOrderByCreatedAtDesc(
            UUID organizationId,
            UUID recipientUserId,
            Pageable pageable
    );

    Optional<NotificationEntity> findByIdAndOrganizationIdAndRecipientUserId(
            UUID id,
            UUID organizationId,
            UUID recipientUserId
    );
}
