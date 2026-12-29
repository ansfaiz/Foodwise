package com.foodwise.backend.common.db;

import jakarta.annotation.PostConstruct;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;

/**
 * Applies transaction-local PostgreSQL/TiDB lock_timeout settings for write transactions.
 */
@Component
@RequiredArgsConstructor
public class TransactionLockHelper {

    private final EntityManager entityManager;
    private final DataSource dataSource;
    private volatile boolean postgresCompatible = false;

    @PostConstruct
    void detectDatabase() {
        try (Connection conn = dataSource.getConnection()) {
            String product = conn.getMetaData().getDatabaseProductName();
            this.postgresCompatible = product != null && product.toLowerCase().contains("postgresql");
        } catch (Exception ignored) {
            this.postgresCompatible = false;
        }
    }

    /**
     * Sets a 3-second transaction-local lock timeout on PostgreSQL/TiDB connections.
     * Should be called at the start of write transactions before acquiring row locks.
     */
    public void setLockTimeout() {
        if (postgresCompatible) {
            entityManager.createNativeQuery("SET LOCAL lock_timeout = '3s'").executeUpdate();
        }
    }
}
