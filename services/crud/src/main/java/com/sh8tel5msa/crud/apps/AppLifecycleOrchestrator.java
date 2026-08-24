package com.sh8tel5msa.crud.apps;

import com.sh8tel5msa.crud.apps.appdatabase.AppDatabase;
import com.sh8tel5msa.crud.apps.appdatabase.AppDatabaseRepository;
import com.sh8tel5msa.crud.apps.deployments.DeploymentOrchestrator;
import com.sh8tel5msa.crud.apps.deployments.DeploymentService;
import com.sh8tel5msa.crud.apps.deployments.TriggerType;
import com.sh8tel5msa.crud.apps.envvars.EnvVar;
import com.sh8tel5msa.crud.common.errors.GitHubValidationException;
import com.sh8tel5msa.crud.common.errors.ResourceNotFoundException;
import com.sh8tel5msa.crud.common.logging.CorrelationIdContext;
import com.sh8tel5msa.crud.common.momiji.MomijiService;
import com.sh8tel5msa.crud.common.storage.StorageService;
import com.sh8tel5msa.crud.databases.DatabaseMapper;
import com.sh8tel5msa.crud.databases.DatabaseService;
import com.sh8tel5msa.crud.github.GitHubService;
import com.sh8tel5msa.crud.github.dto.InternalGithubVerifyPost400Response;
import com.sh8tel5msa.crud.github.dto.InternalGithubVerifyPostRequest;
import java.net.URI;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.reactive.function.client.WebClientResponseException;

@Slf4j
@RequiredArgsConstructor
@Service
public class AppLifecycleOrchestrator {

    private final AppService appService;
    private final DatabaseService databaseService;
    private final DeploymentService deploymentService;
    private final StorageService storageService;
    private final GitHubService gitHubService;
    private final MomijiService momijiService;
    private final DeploymentOrchestrator deploymentOrchestrator;
    private final AppDatabaseRepository appDatabaseRepository;
    private final DatabaseMapper databaseMapper;
    private final com.sh8tel5msa.crud.common.auth.UserContext userContext;
    private final com.sh8tel5msa.crud.organizations.OrganizationMemberRepository organizationMemberRepository;

    @Transactional
    public App deleteApplication(Integer appId) {
        App app = appService.getApp(appId);

        if (app.getOrganization() != null) {
            String username = userContext.getUsername();
            boolean isCreator =
                app.getUser() != null &&
                username.equals(app.getUser().getUsername());
            boolean isAdmin =
                organizationMemberRepository.existsByOrganization_IdAndUser_UsernameAndAdminTrue(
                    app.getOrganization().getId(),
                    username
                );
            if (!isCreator && !isAdmin) {
                throw new org.springframework.security.authorization.AuthorizationDeniedException(
                    "Only team admins or the app creator can delete team applications"
                );
            }
        }

        log.atInfo()
            .setMessage("Deleting application resources")
            .addKeyValue("action", "delete_app_resources")
            .addKeyValue("app_id", appId)
            .addKeyValue("app_name", app.getAppName())
            .addKeyValue("app_type", app.getAppType())
            .log();

        switch (app.getAppType()) {
            case SERVER -> {
                try {
                    momijiService.deleteApp(
                        CorrelationIdContext.getOrCreate(),
                        app.getAppName(),
                        true
                    );
                    log.atInfo()
                        .setMessage("Deleted Kubernetes resources")
                        .addKeyValue("action", "delete_kube_resources_success")
                        .addKeyValue("app_name", app.getAppName())
                        .log();
                } catch (ResourceNotFoundException e) {
                    log.atWarn()
                        .setMessage("Kubernetes resources not found")
                        .addKeyValue(
                            "action",
                            "delete_kube_resources_not_found"
                        )
                        .addKeyValue("app_name", app.getAppName())
                        .addKeyValue("error", e.getMessage())
                        .log();
                }
            }
            case STATIC -> {
                storageService.deleteBucket(app.getAppName());
                log.atInfo()
                    .setMessage("Deleted static bucket")
                    .addKeyValue("action", "delete_static_bucket_success")
                    .addKeyValue("app_name", app.getAppName())
                    .log();
            }
            case DOCKER_IMAGE -> {
                try {
                    momijiService.deleteApp(
                        CorrelationIdContext.getOrCreate(),
                        app.getAppName(),
                        false
                    );
                    log.atInfo()
                        .setMessage("Deleted Kubernetes resources")
                        .addKeyValue("action", "delete_kube_resources_success")
                        .addKeyValue("app_name", app.getAppName())
                        .log();
                } catch (ResourceNotFoundException e) {
                    log.atWarn()
                        .setMessage("Kubernetes resources not found")
                        .addKeyValue(
                            "action",
                            "delete_kube_resources_not_found"
                        )
                        .addKeyValue("app_name", app.getAppName())
                        .addKeyValue("error", e.getMessage())
                        .log();
                }
            }
        }

        appService.deleteAppFromDb(appId);
        log.atInfo()
            .setMessage("Deleted application record")
            .addKeyValue("action", "delete_app_db_record_success")
            .addKeyValue("app_id", appId)
            .log();
        return app;
    }

    @Transactional
    public AppProvisionResult provisionNewApp(App app, List<EnvVar> envVars) {
        return provisionNewApp(app, envVars, null);
    }

    @Transactional
    public AppProvisionResult provisionNewApp(
        App app,
        List<EnvVar> envVars,
        Integer organizationId
    ) {
        log.atInfo()
            .setMessage("Starting application provisioning")
            .addKeyValue("action", "provision_app")
            .addKeyValue("app_name", app.getAppName())
            .addKeyValue("repo_url", app.getRepoUrl())
            .addKeyValue("branch", app.getBranch())
            .addKeyValue("organization_id", organizationId)
            .log();

        try {
            String commitSha = null;
            String commitMessage = null;
            String authorName = null;
            String authorAvatarUrl = null;

            if (app.getAppType() != AppType.DOCKER_IMAGE) {
                var verifyRequest = new InternalGithubVerifyPostRequest(
                    URI.create(app.getRepoUrl())
                );

                verifyRequest.setBranch(app.getBranch());

                // WebClient throws on error, need to catch and handle manually
                var verifyResponse = gitHubService.verify(
                    CorrelationIdContext.getOrCreate(),
                    verifyRequest
                );

                var successBody = verifyResponse.getBody();
                commitSha = successBody.getCommitSha();
                commitMessage = successBody.getCommitMessage();
                authorName = successBody.getAuthorName();
                if (successBody.getAuthorAvatarUrl() != null) {
                    authorAvatarUrl = successBody
                        .getAuthorAvatarUrl()
                        .toString();
                }

                log.atInfo()
                    .setMessage("GitHub verification succeeded")
                    .addKeyValue(
                        "action",
                        "provision_app_github_verify_success"
                    )
                    .addKeyValue("app_name", app.getAppName())
                    .addKeyValue("commit_sha", commitSha)
                    .log();
            }

            var newApp = organizationId != null
                ? appService.createApp(app, envVars, organizationId)
                : appService.createApp(app, envVars);
            log.atInfo()
                .setMessage("Created application record")
                .addKeyValue("action", "provision_app_db_record_created")
                .addKeyValue("app_id", newApp.getId())
                .addKeyValue("app_name", newApp.getAppName())
                .log();

            var deployment = deploymentOrchestrator.startDeployment(
                newApp,
                TriggerType.INITIAL,
                commitSha,
                commitMessage,
                authorName,
                authorAvatarUrl
            );

            log.atInfo()
                .setMessage("Provisioned application")
                .addKeyValue("action", "provision_app_success")
                .addKeyValue("app_id", newApp.getId())
                .addKeyValue("deployment_id", deployment.getId())
                .log();
            return new AppProvisionResult(app, deployment);
        } catch (WebClientResponseException e) {
            if (e.getStatusCode().is4xxClientError()) {
                var errorBody = e.getResponseBodyAs(
                    InternalGithubVerifyPost400Response.class
                );

                log.atWarn()
                    .setMessage("GitHub verification failed")
                    .addKeyValue("action", "provision_app_github_verify_failed")
                    .addKeyValue("app_name", app.getAppName())
                    .addKeyValue("error", errorBody.getError())
                    .log();
                throw new GitHubValidationException(errorBody.getError());
            }

            throw e;
        }
    }

    @Transactional
    public void connectDatabaseToApp(
        Integer appId,
        Integer dbId,
        String alias
    ) {
        log.atInfo()
            .setMessage("Connecting database to application")
            .addKeyValue("action", "connect_db_to_app")
            .addKeyValue("app_id", appId)
            .addKeyValue("db_id", dbId)
            .addKeyValue("alias", alias)
            .log();
        // If both app and db exists, means that the same user owns them and it's safe to connect
        var app = appService.getApp(appId);
        var db = databaseService.getDatabase(dbId);

        var dbUserVar = new EnvVar();
        dbUserVar.setName(alias + "_DB_USER");
        dbUserVar.setValue(db.getUsername());
        app.addEnvVar(dbUserVar);

        var dbPasswordVar = new EnvVar();
        dbPasswordVar.setName(alias + "_DB_PASSWORD");
        dbPasswordVar.setValue(db.getPassword());
        dbPasswordVar.setIsSecret(true);
        app.addEnvVar(dbPasswordVar);

        var dbHostVar = new EnvVar();
        dbHostVar.setName(alias + "_DB_HOST");
        dbHostVar.setValue(db.getHost());
        app.addEnvVar(dbHostVar);

        var dbPortVar = new EnvVar();
        dbPortVar.setName(alias + "_DB_PORT");
        dbPortVar.setValue(db.getPort().toString());
        app.addEnvVar(dbPortVar);

        var dbUrlVar = new EnvVar();
        dbUrlVar.setName(alias + "_DB_URL");
        dbUrlVar.setValue(databaseMapper.generateConnectionString(db, false));
        dbUrlVar.setIsSecret(true);
        app.addEnvVar(dbUrlVar);

        var appDb = new AppDatabase();
        appDb.setAlias(alias);
        appDb.setApp(app);
        appDb.setDb(db);

        appDatabaseRepository.save(appDb);

        var latestDeployment = deploymentService.getLatestDeployment(appId);

        deploymentOrchestrator.startDeployment(
            app,
            TriggerType.CONFIG_CHANGE,
            latestDeployment.getCommitSha(),
            latestDeployment.getCommitMessage(),
            latestDeployment.getAuthorName(),
            latestDeployment.getAuthorAvatarUrl()
        );
        log.atInfo()
            .setMessage("Database connected to application")
            .addKeyValue("action", "connect_db_to_app_success")
            .addKeyValue("app_id", appId)
            .addKeyValue("db_id", dbId)
            .log();
    }

    @Transactional
    public void disconnectDatabaseFromApp(Integer appId, Integer dbId) {
        log.atInfo()
            .setMessage("Disconnecting database from application")
            .addKeyValue("action", "disconnect_db_from_app")
            .addKeyValue("app_id", appId)
            .addKeyValue("db_id", dbId)
            .log();
        var app = appService.getApp(appId);
        var appDb = appDatabaseRepository
            .findByAppIdAndDbId(appId, dbId)
            .orElseThrow(() ->
                new ResourceNotFoundException(
                    AppDatabase.class,
                    "AppId: " + appId + " DbId: " + dbId
                )
            );

        var envVars = app.getEnvVars();
        envVars.removeIf(e -> e.getName().startsWith(appDb.getAlias() + "_DB"));

        app.setEnvVars(envVars);
        appDatabaseRepository.delete(appDb);

        var latestDeployment = deploymentService.getLatestDeployment(appId);

        deploymentOrchestrator.startDeployment(
            app,
            TriggerType.CONFIG_CHANGE,
            latestDeployment.getCommitSha(),
            latestDeployment.getCommitMessage(),
            latestDeployment.getAuthorName(),
            latestDeployment.getAuthorAvatarUrl()
        );

        log.atInfo()
            .setMessage("Database disconnected from application")
            .addKeyValue("action", "disconnect_db_from_app_success")
            .addKeyValue("app_id", appId)
            .addKeyValue("db_id", dbId)
            .log();
    }
}
