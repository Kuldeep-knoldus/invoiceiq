package com.nashtech.invoiceiq.organization.infrastructure;

import com.nashtech.invoiceiq.organization.domain.OrganizationStatus;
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
@Table(name = "organization")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OrganizationEntity {

    @Id
    private UUID id;

    @Column(nullable = false, length = 255)
    private String name;

    @Column(nullable = false, unique = true, length = 120)
    private String slug;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "default_country_code", nullable = false, length = 2)
    private String defaultCountryCode;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "default_currency_code", nullable = false, length = 3)
    private String defaultCurrencyCode;

    @Column(name = "business_timezone", nullable = false, length = 64)
    private String businessTimezone;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private OrganizationStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public OrganizationEntity(
            UUID id,
            String name,
            String slug,
            String defaultCountryCode,
            String defaultCurrencyCode,
            String businessTimezone,
            OrganizationStatus status,
            Instant now
    ) {
        this.id = id;
        this.name = name;
        this.slug = slug;
        this.defaultCountryCode = defaultCountryCode;
        this.defaultCurrencyCode = defaultCurrencyCode;
        this.businessTimezone = businessTimezone;
        this.status = status;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void updateDetails(
            String name,
            String defaultCountryCode,
            String defaultCurrencyCode,
            String businessTimezone,
            Instant now
    ) {
        this.name = name;
        this.defaultCountryCode = defaultCountryCode;
        this.defaultCurrencyCode = defaultCurrencyCode;
        this.businessTimezone = businessTimezone;
        this.updatedAt = now;
    }

    public void archive(Instant now) {
        this.status = OrganizationStatus.ARCHIVED;
        this.updatedAt = now;
    }
}
