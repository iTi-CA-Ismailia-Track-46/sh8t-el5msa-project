package com.sh8tel5msa.crud.databases;

import com.sh8tel5msa.crud.common.BaseAuditableEntity;
import com.sh8tel5msa.crud.common.security.PasswordEncryptionConverter;
import com.sh8tel5msa.crud.users.User;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "database_instances")
@Getter
@Setter
public class DatabaseInstance extends BaseAuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "db_type")
    private DatabaseType dbType;

    @Column(name = "db_name", unique = true)
    private String dbName;

    private String username;

    @Convert(converter = PasswordEncryptionConverter.class)
    private String password;

    private String host;
    private Integer port;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "organization_id")
    private com.sh8tel5msa.crud.organizations.Organization organization;
}
