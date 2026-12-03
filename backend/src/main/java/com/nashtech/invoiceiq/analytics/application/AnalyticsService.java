package com.nashtech.invoiceiq.analytics.application;

import com.nashtech.invoiceiq.common.application.TenantContext;
import com.nashtech.invoiceiq.invoice.application.InvoiceFacade;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AnalyticsService {

    private final InvoiceFacade invoiceFacade;

    @Transactional(readOnly = true)
    public DashboardSummaryView getDashboard(LocalDate fromDate, LocalDate toDate) {
        UUID orgId = TenantContext.requireOrganizationId();
        LocalDate effectiveTo = toDate != null ? toDate : LocalDate.now(ZoneOffset.UTC);
        LocalDate effectiveFrom = fromDate != null ? fromDate : effectiveTo.minusDays(30);

        Instant fromInstant = effectiveFrom.atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant toInstant = effectiveTo.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();

        List<InvoiceFacade.StatusAggregate> breakdown =
                invoiceFacade.getDashboardAggregates(orgId, fromInstant, toInstant);

        long totalCount = breakdown.stream().mapToLong(InvoiceFacade.StatusAggregate::count).sum();
        return new DashboardSummaryView(effectiveFrom, effectiveTo, totalCount, breakdown);
    }

    public record DashboardSummaryView(
            LocalDate fromDate,
            LocalDate toDate,
            long totalInvoiceCount,
            List<InvoiceFacade.StatusAggregate> statusBreakdown
    ) {
    }
}
