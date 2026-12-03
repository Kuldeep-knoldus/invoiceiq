package com.nashtech.invoiceiq.common.api;

import org.springframework.data.domain.Page;

import java.util.List;

/**
 * Stable pagination response DTO matching the frontend PageResponse contract
 * without serializing Spring Data {@code PageImpl} directly.
 */
public record PageResponse<T>(
        List<T> content,
        long totalElements,
        int totalPages,
        int size,
        int number
) {
    public static <T> PageResponse<T> from(Page<T> page) {
        return new PageResponse<>(
                page.getContent(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.getSize(),
                page.getNumber()
        );
    }
}
