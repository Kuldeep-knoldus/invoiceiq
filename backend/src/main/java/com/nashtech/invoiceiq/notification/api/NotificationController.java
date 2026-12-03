package com.nashtech.invoiceiq.notification.api;

import com.nashtech.invoiceiq.common.api.PageResponse;
import com.nashtech.invoiceiq.notification.application.NotificationService;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public PageResponse<NotificationService.NotificationView> listNotifications(@PageableDefault(size = 20) Pageable pageable) {
        return PageResponse.from(notificationService.listMyNotifications(pageable));
    }

    @PostMapping("/{notificationId}/read")
    public NotificationService.NotificationView markRead(@PathVariable UUID notificationId) {
        return notificationService.markRead(notificationId);
    }
}
