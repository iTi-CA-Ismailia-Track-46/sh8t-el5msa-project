package com.sh8tel5msa.crud.apps.appdatabase;

import com.sh8tel5msa.crud.apps.App;
import com.sh8tel5msa.crud.common.BaseAuditableEntity;
import com.sh8tel5msa.crud.databases.DatabaseInstance;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(
    name = "apps_databases",
    uniqueConstraints = {
        @UniqueConstraint(columnNames = { "app_id", "db_id" }),
        @UniqueConstraint(columnNames = { "app_id", "alias" }),
    }
)
@Getter
@Setter
public class AppDatabase extends BaseAuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @JoinColumn(name = "app_id")
    private App app;

    @ManyToOne(cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @JoinColumn(name = "db_id")
    private DatabaseInstance db;

    @Column(name = "alias", nullable = false)
    private String alias;
}
