package com.nashtech.invoiceiq.vendor.infrastructure;

import com.nashtech.invoiceiq.vendor.domain.VendorStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "vendor")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class VendorEntity {

    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "vendor_code", length = 64)
    private String vendorCode;

    @Column(name = "legal_name", nullable = false, length = 255)
    private String legalName;

    @Column(name = "display_name", nullable = false, length = 255)
    private String displayName;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "country_code", nullable = false, length = 2)
    private String countryCode;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "default_currency_code", nullable = false, length = 3)
    private String defaultCurrencyCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private VendorStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public VendorEntity(
            UUID id,
            UUID organizationId,
            String vendorCode,
            String legalName,
            String displayName,
            String countryCode,
            String defaultCurrencyCode,
            VendorStatus status,
            Instant now
    ) {
        this.id = id;
        this.organizationId = organizationId;
        this.vendorCode = vendorCode;
        this.legalName = legalName;
        this.displayName = displayName;
        this.countryCode = countryCode;
        this.defaultCurrencyCode = defaultCurrencyCode;
        this.status = status;
        this.createdAt = now;
        this.updatedAt = now;
    }
}
