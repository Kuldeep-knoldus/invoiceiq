package com.nashtech.invoiceiq.validation.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ValidationFindingJpaRepository extends JpaRepository<ValidationFindingEntity, UUID> {
}
