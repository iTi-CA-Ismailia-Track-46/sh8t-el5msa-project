package com.sh8tel5msa.crud.apps;

import com.sh8tel5msa.crud.apps.deployments.Deployment;
import com.sh8tel5msa.crud.apps.envvars.EnvVar;
import com.sh8tel5msa.crud.common.BaseAuditableEntity;
import com.sh8tel5msa.crud.users.User;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.util.HashSet;
import java.util.Set;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(
    name = "apps",
    indexes = {
        @Index(name = "idx_repo_url_branch", columnList = "repo_url, branch"),
    }
)
@Getter
@Setter
public class App extends BaseAuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "app_name", unique = true)
    private String appName;

    @Column(name = "repo_url")
    private String repoUrl;

    private String branch;

    @Enumerated(EnumType.STRING)
    private AppType appType;

    @Column(name = "root_directory")
    private String rootDirectory;

    // For server type
    private Integer port;
    private String dockerfilePath;

    // For static type
    private String buildCommand;
    private String outDir;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AppStatus status = AppStatus.PENDING;

    /** last kaniko job name, for status polling  */
    @Column(name = "current_job_name")
    private String currentJobName;

    /** last successfully built commit sha*/
    @Column(name = "current_sha")
    private String currentSha;

    /** assigned gateway URL */
    private String url;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @OneToMany(
        mappedBy = "app",
        cascade = CascadeType.ALL,
        orphanRemoval = true
    )
    private Set<EnvVar> envVars = new HashSet<>();

    @OneToMany(
        mappedBy = "app",
        cascade = CascadeType.ALL,
        orphanRemoval = true
    )
    private Set<Deployment> deployments = new HashSet<>();

    public void addEnvVar(EnvVar envVar) {
        envVar.setApp(this);
        envVars.add(envVar);
    }

    public void deleteEnvVar(String key) {
        envVars.removeIf(env -> env.getName().equals(key));
    }
}
