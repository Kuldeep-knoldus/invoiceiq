package com.nashtech.invoiceiq.validation.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ValidationRunJpaRepository extends JpaRepository<ValidationRunEntity, UUID> {
}
