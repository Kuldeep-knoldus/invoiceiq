package com.nashtech.invoiceiq.notification.application;

import com.nashtech.invoiceiq.common.application.ResourceNotFoundException;
import com.nashtech.invoiceiq.common.application.TenantContext;
import com.nashtech.invoiceiq.common.domain.AuthenticatedPrincipal;
import com.nashtech.invoiceiq.notification.infrastructure.NotificationEntity;
import com.nashtech.invoiceiq.notification.infrastructure.NotificationJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationJpaRepository notificationRepository;

    @Transactional
    public void sendNotification(
            UUID organizationId,
            UUID recipientUserId,
            String notificationType,
            String title,
            String body
    ) {
        notificationRepository.save(new NotificationEntity(
                UUID.randomUUID(),
                organizationId,
                recipientUserId,
                notificationType,
                title,
                body,
                Instant.now()
        ));
    }

    @Transactional(readOnly = true)
    public Page<NotificationView> listMyNotifications(Pageable pageable) {
        AuthenticatedPrincipal principal = TenantContext.requirePrincipal();
        return notificationRepository
                .findAllByOrganizationIdAndRecipientUserIdOrderByCreatedAtDesc(
                        principal.organizationId(), principal.userId(), pageable)
                .map(NotificationService::toView);
    }

    @Transactional
    public NotificationView markRead(UUID notificationId) {
        AuthenticatedPrincipal principal = TenantContext.requirePrincipal();
        NotificationEntity entity = notificationRepository
                .findByIdAndOrganizationIdAndRecipientUserId(
                        notificationId, principal.organizationId(), principal.userId())
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found"));
        entity.markRead(Instant.now());
        return toView(notificationRepository.save(entity));
    }

    private static NotificationView toView(NotificationEntity entity) {
        return new NotificationView(
                entity.getId(),
                entity.getNotificationType(),
                entity.getTitle(),
                entity.getBody(),
                entity.getReadAt(),
                entity.getCreatedAt()
        );
    }

    public record NotificationView(
            UUID id,
            String notificationType,
            String title,
            String body,
            Instant readAt,
            Instant createdAt
    ) {
    }
}
