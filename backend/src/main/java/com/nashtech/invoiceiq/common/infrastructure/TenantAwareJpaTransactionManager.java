package com.nashtech.invoiceiq.common.infrastructure;

import com.nashtech.invoiceiq.common.application.TenantContext;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.Session;
import org.springframework.orm.jpa.EntityManagerHolder;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.sql.PreparedStatement;
import java.util.UUID;

/**
 * Sets PostgreSQL transaction-local RLS context (`app.current_organization_id`) on every
 * JPA transaction start using `set_config(..., is_local := true)` so HikariCP connections
 * never leak tenant state across transactions.
 */
public class TenantAwareJpaTransactionManager extends JpaTransactionManager {

    public TenantAwareJpaTransactionManager(EntityManagerFactory entityManagerFactory) {
        super(entityManagerFactory);
    }

    @Override
    protected void doBegin(Object transaction, TransactionDefinition definition) {
        super.doBegin(transaction, definition);
        EntityManagerFactory emf = obtainEntityManagerFactory();
        EntityManagerHolder emHolder = (EntityManagerHolder) TransactionSynchronizationManager.getResource(emf);
        if (emHolder == null) {
            return;
        }
        String orgIdValue = TenantContext.currentOrganizationId()
                .map(UUID::toString)
                .orElse("");
        emHolder.getEntityManager().unwrap(Session.class).doWork(connection -> {
            try (PreparedStatement ps = connection.prepareStatement(
                    "SELECT set_config('app.current_organization_id', ?, true)")) {
                ps.setString(1, orgIdValue);
                ps.execute();
            }
        });
    }
}
