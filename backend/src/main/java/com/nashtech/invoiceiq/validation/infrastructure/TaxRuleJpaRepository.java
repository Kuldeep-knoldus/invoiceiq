package com.nashtech.invoiceiq.validation.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface TaxRuleJpaRepository extends JpaRepository<TaxRuleEntity, UUID> {

    @Query("""
            SELECT t FROM TaxRuleEntity t
            WHERE t.countryCode = :countryCode
              AND t.isActive = true
              AND t.effectiveFrom <= :effectiveDate
              AND (t.effectiveTo IS NULL OR t.effectiveTo >= :effectiveDate)
            """)
    List<TaxRuleEntity> findActiveRulesForDate(
            @Param("countryCode") String countryCode,
            @Param("effectiveDate") LocalDate effectiveDate
    );
}
