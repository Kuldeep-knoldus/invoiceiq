package com.nashtech.invoiceiq.purchaseorder.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record CreatePurchaseOrderRequest(
        @NotNull UUID vendorId,
        @NotBlank @Size(max = 128) String poNumber,
        @Size(min = 3, max = 3) String currencyCode,
        @NotNull LocalDate orderDate,
        LocalDate validUntil,
        @NotEmpty List<@Valid LineRequest> lines
) {
    public record LineRequest(
            @NotBlank @Size(max = 512) String description,
            @Size(max = 128) String itemCode,
            @NotNull @DecimalMin("0.000001") BigDecimal orderedQuantity,
            @NotNull @DecimalMin("0.0000") BigDecimal unitPrice,
            @DecimalMin("0.0") BigDecimal quantityTolerance,
            @DecimalMin("0.0") BigDecimal priceTolerance
    ) {
    }
}
