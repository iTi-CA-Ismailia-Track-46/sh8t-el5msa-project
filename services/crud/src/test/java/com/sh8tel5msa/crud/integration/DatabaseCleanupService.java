package com.sh8tel5msa.crud.integration;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DatabaseCleanupService {

    @PersistenceContext
    private EntityManager entityManager;

    @Transactional
    public void execute() {
        entityManager.flush();
        // Disable referential integrity for cleanup
        entityManager
            .createNativeQuery("SET CONSTRAINTS ALL DEFERRED")
            .executeUpdate();

        // More reliable way: get from metadata or hardcode for now to be safe
        String[] tables = {
            "env_vars",
            "deployments",
            "apps_databases",
            "database_instances",
            "apps",
            "organization_members",
            "organizations",
            "users",
        };

        for (String tableName : tables) {
            entityManager
                .createNativeQuery("TRUNCATE TABLE " + tableName + " CASCADE")
                .executeUpdate();
        }
    }
}
