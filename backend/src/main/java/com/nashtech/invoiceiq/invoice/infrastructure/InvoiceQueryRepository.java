package com.nashtech.invoiceiq.invoice.infrastructure;

import com.nashtech.invoiceiq.invoice.application.InvoiceFacade;
import com.nashtech.invoiceiq.invoice.application.InvoiceSearchFilter;
import com.nashtech.invoiceiq.invoice.application.InvoiceSummaryView;
import com.querydsl.core.BooleanBuilder;
import com.querydsl.core.types.OrderSpecifier;
import com.querydsl.core.types.Projections;
import com.querydsl.jpa.impl.JPAQueryFactory;
import jakarta.persistence.EntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Repository
public class InvoiceQueryRepository {

    private final JPAQueryFactory queryFactory;

    public InvoiceQueryRepository(EntityManager entityManager) {
        this.queryFactory = new JPAQueryFactory(entityManager);
    }

    public Page<InvoiceSummaryView> search(UUID organizationId, InvoiceSearchFilter filter, Pageable pageable) {
        QInvoiceEntity invoice = QInvoiceEntity.invoiceEntity;
        BooleanBuilder predicate = new BooleanBuilder()
                .and(invoice.organizationId.eq(organizationId));

        if (filter != null) {
            if (filter.status() != null) {
                predicate.and(invoice.status.eq(filter.status()));
            }
            if (filter.vendorId() != null) {
                predicate.and(invoice.vendorId.eq(filter.vendorId()));
            }
            if (filter.invoiceNumber() != null && !filter.invoiceNumber().isBlank()) {
                predicate.and(invoice.invoiceNumber.containsIgnoreCase(filter.invoiceNumber().trim()));
            }
            if (filter.fromDate() != null) {
                predicate.and(invoice.invoiceDate.goe(filter.fromDate()));
            }
            if (filter.toDate() != null) {
                predicate.and(invoice.invoiceDate.loe(filter.toDate()));
            }
        }

        List<InvoiceSummaryView> results = queryFactory
                .select(Projections.constructor(
                        InvoiceSummaryView.class,
                        invoice.id,
                        invoice.vendorId,
                        invoice.documentId,
                        invoice.invoiceNumber,
                        invoice.invoiceDate,
                        invoice.dueDate,
                        invoice.currencyCode,
                        invoice.totalAmount,
                        invoice.status,
                        invoice.sourceType,
                        invoice.version,
                        invoice.createdAt
                ))
                .from(invoice)
                .where(predicate)
                .orderBy(resolveOrderSpecifiers(invoice, pageable.getSort()))
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .fetch();

        Long total = queryFactory
                .select(invoice.count())
                .from(invoice)
                .where(predicate)
                .fetchOne();

        return new PageImpl<>(results, pageable, total != null ? total : 0L);
    }

    public List<InvoiceFacade.StatusAggregate> aggregateByStatusAndCurrency(
            UUID organizationId,
            Instant fromInstant,
            Instant toInstant
    ) {
        QInvoiceEntity invoice = QInvoiceEntity.invoiceEntity;
        BooleanBuilder predicate = new BooleanBuilder()
                .and(invoice.organizationId.eq(organizationId));
        if (fromInstant != null) {
            predicate.and(invoice.createdAt.goe(fromInstant));
        }
        if (toInstant != null) {
            predicate.and(invoice.createdAt.loe(toInstant));
        }

        return queryFactory
                .select(Projections.constructor(
                        InvoiceFacade.StatusAggregate.class,
                        invoice.status,
                        invoice.currencyCode,
                        invoice.count(),
                        invoice.totalAmount.sum().coalesce(BigDecimal.ZERO)
                ))
                .from(invoice)
                .where(predicate)
                .groupBy(invoice.status, invoice.currencyCode)
                .fetch();
    }

    private static OrderSpecifier<?>[] resolveOrderSpecifiers(QInvoiceEntity invoice, Sort sort) {
        List<OrderSpecifier<?>> orders = new ArrayList<>();
        for (Sort.Order order : sort) {
            boolean asc = order.isAscending();
            switch (order.getProperty()) {
                case "createdAt" -> orders.add(asc ? invoice.createdAt.asc() : invoice.createdAt.desc());
                case "invoiceDate" -> orders.add(asc ? invoice.invoiceDate.asc() : invoice.invoiceDate.desc());
                case "totalAmount" -> orders.add(asc ? invoice.totalAmount.asc() : invoice.totalAmount.desc());
                case "status" -> orders.add(asc ? invoice.status.asc() : invoice.status.desc());
                default -> { /* Ignore non-allowlisted sort properties */ }
            }
        }
        if (orders.isEmpty()) {
            orders.add(invoice.createdAt.desc());
        }
        return orders.toArray(OrderSpecifier[]::new);
    }
}
