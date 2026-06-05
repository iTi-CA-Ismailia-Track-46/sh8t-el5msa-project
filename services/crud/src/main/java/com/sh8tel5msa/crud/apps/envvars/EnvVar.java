package com.sh8tel5msa.crud.apps.envvars;

import com.sh8tel5msa.crud.apps.App;
import com.sh8tel5msa.crud.common.BaseAuditableEntity;
import com.sh8tel5msa.crud.common.security.PasswordEncryptionConverter;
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
@Table(name = "env_vars")
@Getter
@Setter
public class EnvVar extends BaseAuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    private String name;

    @Convert(converter = PasswordEncryptionConverter.class)
    private String value;

    @Column(name = "is_secret", nullable = false)
    private Boolean isSecret = false;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "app_id")
    private App app;
}
