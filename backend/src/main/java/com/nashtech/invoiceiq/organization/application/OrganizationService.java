package com.nashtech.invoiceiq.organization.application;

import com.nashtech.invoiceiq.common.application.ConflictException;
import com.nashtech.invoiceiq.common.application.ForbiddenException;
import com.nashtech.invoiceiq.common.application.ResourceNotFoundException;
import com.nashtech.invoiceiq.common.application.TenantContext;
import com.nashtech.invoiceiq.common.domain.AuthenticatedPrincipal;
import com.nashtech.invoiceiq.organization.domain.OrganizationStatus;
import com.nashtech.invoiceiq.organization.infrastructure.OrganizationEntity;
import com.nashtech.invoiceiq.organization.infrastructure.OrganizationJpaRepository;
import com.nashtech.invoiceiq.organization.infrastructure.OrganizationSettingEntity;
import com.nashtech.invoiceiq.organization.infrastructure.OrganizationSettingJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class OrganizationService implements OrganizationFacade {

    private final OrganizationJpaRepository organizationRepository;
    private final OrganizationSettingJpaRepository settingRepository;

    @Override
    @Transactional
    public OrganizationInfo createOrganization(CreateOrganizationCommand command) {
        String normalizedSlug = command.slug().trim().toLowerCase(Locale.ROOT);
        if (organizationRepository.existsBySlug(normalizedSlug)) {
            throw new ConflictException("Organization slug already exists: " + normalizedSlug);
        }
        String countryCode = command.defaultCountryCode() != null
                ? command.defaultCountryCode().trim().toUpperCase(Locale.ROOT)
                : "IN";
        String currencyCode = command.defaultCurrencyCode() != null
                ? command.defaultCurrencyCode().trim().toUpperCase(Locale.ROOT)
                : "INR";
        String timezone = command.businessTimezone() != null && !command.businessTimezone().isBlank()
                ? command.businessTimezone().trim()
                : "Asia/Kolkata";

        OrganizationEntity saved = organizationRepository.save(new OrganizationEntity(
                UUID.randomUUID(),
                command.name().trim(),
                normalizedSlug,
                countryCode,
                currencyCode,
                timezone,
                OrganizationStatus.ACTIVE,
                Instant.now()
        ));
        return toInfo(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public OrganizationInfo requireActiveOrganization(UUID organizationId) {
        OrganizationEntity entity = organizationRepository.findById(organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Organization not found"));
        if (entity.getStatus() != OrganizationStatus.ACTIVE) {
            throw new ForbiddenException("Organization is not active");
        }
        return toInfo(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, OrganizationInfo> findAllByIds(Collection<UUID> organizationIds) {
        if (organizationIds == null || organizationIds.isEmpty()) {
            return Map.of();
        }
        return organizationRepository.findAllById(organizationIds).stream()
                .map(OrganizationService::toInfo)
                .collect(Collectors.toMap(OrganizationInfo::id, Function.identity()));
    }

    @Transactional(readOnly = true)
    public OrganizationInfo getCurrentOrganization() {
        UUID organizationId = TenantContext.requireOrganizationId();
        return requireActiveOrganization(organizationId);
    }

    @Transactional(readOnly = true)
    public List<OrganizationSettingView> getCurrentSettings() {
        UUID organizationId = TenantContext.requireOrganizationId();
        return settingRepository.findAllByOrganizationIdOrderBySettingKeyAsc(organizationId).stream()
                .map(OrganizationService::toSettingView)
                .toList();
    }

    @Transactional
    public OrganizationSettingView upsertSetting(String settingKey, Map<String, Object> settingValue) {
        AuthenticatedPrincipal principal = TenantContext.requirePrincipal();
        UUID organizationId = principal.organizationId();
        String normalizedKey = settingKey.trim();
        Instant now = Instant.now();

        OrganizationSettingEntity entity = settingRepository
                .findByOrganizationIdAndSettingKey(organizationId, normalizedKey)
                .map(existing -> {
                    existing.updateValue(settingValue, principal.userId(), now);
                    return existing;
                })
                .orElseGet(() -> new OrganizationSettingEntity(
                        UUID.randomUUID(),
                        organizationId,
                        normalizedKey,
                        settingValue,
                        principal.userId(),
                        now
                ));

        return toSettingView(settingRepository.save(entity));
    }

    private static OrganizationInfo toInfo(OrganizationEntity entity) {
        return new OrganizationInfo(
                entity.getId(),
                entity.getName(),
                entity.getSlug(),
                entity.getDefaultCountryCode(),
                entity.getDefaultCurrencyCode(),
                entity.getBusinessTimezone(),
                entity.getStatus()
        );
    }

    private static OrganizationSettingView toSettingView(OrganizationSettingEntity entity) {
        return new OrganizationSettingView(
                entity.getId(),
                entity.getSettingKey(),
                entity.getSettingValueJson(),
                entity.getUpdatedBy(),
                entity.getUpdatedAt()
        );
    }
}
