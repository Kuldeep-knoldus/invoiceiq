package com.nashtech.invoiceiq.organization.application;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record OrganizationSettingView(
        UUID id,
        String settingKey,
        Map<String, Object> settingValue,
        UUID updatedBy,
        Instant updatedAt
) {
}
