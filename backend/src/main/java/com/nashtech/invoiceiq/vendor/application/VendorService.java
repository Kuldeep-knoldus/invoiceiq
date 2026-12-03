package com.nashtech.invoiceiq.vendor.application;

import com.nashtech.invoiceiq.audit.application.AuditFacade;
import com.nashtech.invoiceiq.audit.application.RecordAuditEventCommand;
import com.nashtech.invoiceiq.audit.domain.ActorType;
import com.nashtech.invoiceiq.common.application.ConflictException;
import com.nashtech.invoiceiq.common.application.ForbiddenException;
import com.nashtech.invoiceiq.common.application.ResourceNotFoundException;
import com.nashtech.invoiceiq.common.application.TenantContext;
import com.nashtech.invoiceiq.common.domain.AuthenticatedPrincipal;
import com.nashtech.invoiceiq.vendor.domain.VendorStatus;
import com.nashtech.invoiceiq.vendor.infrastructure.VendorEntity;
import com.nashtech.invoiceiq.vendor.infrastructure.VendorJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class VendorService implements VendorFacade {

    private final VendorJpaRepository vendorRepository;
    private final AuditFacade auditFacade;

    @Transactional
    public VendorInfo createVendor(CreateVendorCommand command) {
        AuthenticatedPrincipal principal = TenantContext.requirePrincipal();
        UUID organizationId = principal.organizationId();

        String normalizedCode = command.vendorCode() != null && !command.vendorCode().isBlank()
                ? command.vendorCode().trim().toUpperCase(Locale.ROOT)
                : null;
        if (normalizedCode != null && vendorRepository.existsByOrganizationIdAndVendorCode(organizationId, normalizedCode)) {
            throw new ConflictException("Vendor code already exists: " + normalizedCode);
        }

        String legalName = command.legalName().trim();
        String displayName = command.displayName() != null && !command.displayName().isBlank()
                ? command.displayName().trim()
                : legalName;
        String countryCode = command.countryCode() != null && !command.countryCode().isBlank()
                ? command.countryCode().trim().toUpperCase(Locale.ROOT)
                : "IN";
        String currencyCode = command.defaultCurrencyCode() != null && !command.defaultCurrencyCode().isBlank()
                ? command.defaultCurrencyCode().trim().toUpperCase(Locale.ROOT)
                : "INR";

        VendorEntity saved = vendorRepository.save(new VendorEntity(
                UUID.randomUUID(),
                organizationId,
                normalizedCode,
                legalName,
                displayName,
                countryCode,
                currencyCode,
                VendorStatus.ACTIVE,
                Instant.now()
        ));

        auditFacade.recordEvent(new RecordAuditEventCommand(
                organizationId,
                ActorType.USER,
                principal.userId(),
                "VENDOR_CREATED",
                "VENDOR",
                saved.getId(),
                null,
                null,
                Map.of("legalName", saved.getLegalName(), "countryCode", saved.getCountryCode())
        ));

        return toInfo(saved);
    }

    @Transactional(readOnly = true)
    public Page<VendorInfo> listVendors(Pageable pageable) {
        UUID organizationId = TenantContext.requireOrganizationId();
        return vendorRepository.findAllByOrganizationId(organizationId, pageable).map(VendorService::toInfo);
    }

    @Transactional(readOnly = true)
    public VendorInfo getVendor(UUID vendorId) {
        UUID organizationId = TenantContext.requireOrganizationId();
        return vendorRepository.findByIdAndOrganizationId(vendorId, organizationId)
                .map(VendorService::toInfo)
                .orElseThrow(() -> new ResourceNotFoundException("Vendor not found"));
    }

    @Override
    @Transactional(readOnly = true)
    public VendorInfo requireActiveVendor(UUID organizationId, UUID vendorId) {
        VendorEntity entity = vendorRepository.findByIdAndOrganizationId(vendorId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Vendor not found"));
        if (entity.getStatus() != VendorStatus.ACTIVE) {
            throw new ForbiddenException("Vendor is not active");
        }
        return toInfo(entity);
    }

    private static VendorInfo toInfo(VendorEntity entity) {
        return new VendorInfo(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getVendorCode(),
                entity.getLegalName(),
                entity.getDisplayName(),
                entity.getCountryCode(),
                entity.getDefaultCurrencyCode(),
                entity.getStatus()
        );
    }
}
