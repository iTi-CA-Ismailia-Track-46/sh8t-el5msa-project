package com.sh8tel5msa.crud.apps;

import com.sh8tel5msa.crud.apps.appdatabase.AppDatabase;
import com.sh8tel5msa.crud.apps.appdatabase.AppDatabaseRepository;
import com.sh8tel5msa.crud.apps.envvars.EnvVar;
import com.sh8tel5msa.crud.common.auth.UserContext;
import com.sh8tel5msa.crud.common.errors.ResourceAlreadyExistsException;
import com.sh8tel5msa.crud.common.errors.ResourceNotFoundException;
import com.sh8tel5msa.crud.users.UserService;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class AppService {

    private final AppRepository appRepository;
    private final AppDatabaseRepository appDatabaseRepository;
    private final UserService userService;
    private final UserContext userContext;
    private final com.sh8tel5msa.crud.organizations.OrganizationRepository organizationRepository;

    @Transactional
    public App createApp(App app, List<EnvVar> envVars) {
        return createApp(app, envVars, null);
    }

    @Transactional
    public App createApp(App app, List<EnvVar> envVars, Integer organizationId) {
        var user = userService.getCurrentUser();

        log.atInfo()
            .setMessage("Persisting application")
            .addKeyValue("action", "app_persist_requested")
            .addKeyValue("username", user.getUsername())
            .addKeyValue("app_name", app.getAppName())
            .addKeyValue("repo_url", app.getRepoUrl())
            .addKeyValue("branch", app.getBranch())
            .addKeyValue("env_var_count", envVars.size())
            .log();

        if (appRepository.existsByAppName(app.getAppName())) {
            throw new ResourceAlreadyExistsException(App.class);
        }

        app.setUser(user);
        if (organizationId != null) {
            var org = organizationRepository
                .findByIdAndUserId(organizationId, user.getId())
                .orElseThrow(() ->
                    new ResourceNotFoundException(
                        com.sh8tel5msa.crud.organizations.Organization.class,
                        organizationId
                    )
                );
            app.setOrganization(org);
        }
        envVars.forEach(app::addEnvVar);

        var savedApp = appRepository.save(app);
        log.atInfo()
            .setMessage("Persisted application")
            .addKeyValue("action", "app_persist_completed")
            .addKeyValue("app_id", savedApp.getId())
            .addKeyValue("username", user.getUsername())
            .addKeyValue("app_name", savedApp.getAppName())
            .log();
        return savedApp;
    }

    public List<App> getAppsForUser() {
        return getAppsForUser(null);
    }

    public List<App> getAppsForUser(Integer organizationId) {
        String username = userContext.getUsername();
        if (organizationId != null) {
            var user = userService.getCurrentUser();
            organizationRepository
                .findByIdAndUserId(organizationId, user.getId())
                .orElseThrow(() ->
                    new ResourceNotFoundException(
                        com.sh8tel5msa.crud.organizations.Organization.class,
                        organizationId
                    )
                );
            return appRepository.findAllByOrganization_IdOrderByUpdatedAtDesc(
                organizationId
            );
        }
        return appRepository.findAllByUser_UsernameOrderByUpdatedAtDesc(
            username
        );
    }

    /** Gets the associated application accessible to this user (either personal or via organization) */
    public App getApp(Integer appId) {
        String username = userContext.getUsername();
        return appRepository
            .findByIdAndUser_Username(appId, username)
            .or(() ->
                appRepository.findAccessibleByIdAndUsername(appId, username)
            )
            .orElseThrow(() -> new ResourceNotFoundException(App.class, appId));
    }

    public List<App> getApps(String repoUrl, String branch) {
        return appRepository.findAllByRepoUrlAndBranch(repoUrl, branch);
    }

    public App updateApp(Integer appId, App updated) {
        var app = getApp(appId);

        switch (app.getAppType()) {
            case SERVER -> {
                if (updated.getBranch() != null) {
                    app.setBranch(updated.getBranch());
                }

                if (updated.getRootDirectory() != null) {
                    app.setRootDirectory(updated.getRootDirectory());
                }

                if (updated.getPort() != null) {
                    app.setPort(updated.getPort());
                }

                if (updated.getDockerfilePath() != null) {
                    app.setDockerfilePath(updated.getDockerfilePath());
                }
            }
            case STATIC -> {
                if (updated.getBranch() != null) {
                    app.setBranch(updated.getBranch());
                }

                if (updated.getRootDirectory() != null) {
                    app.setRootDirectory(updated.getRootDirectory());
                }

                if (updated.getBuildCommand() != null) {
                    app.setBuildCommand(updated.getBuildCommand());
                }

                if (updated.getOutDir() != null) {
                    app.setOutDir(updated.getOutDir());
                }
            }
            case DOCKER_IMAGE -> {
                if (updated.getPort() != null) {
                    app.setPort(updated.getPort());
                }

                if (updated.getImageRef() != null) {
                    app.setImageRef(updated.getImageRef());
                }
            }
        }

        return appRepository.save(app);
    }

    public Set<EnvVar> getEnvVarsForApp(Integer appId) {
        return appRepository
            .findByIdAndUser_Username(appId, userContext.getUsername())
            .map(App::getEnvVars)
            .orElseThrow(() -> new ResourceNotFoundException(App.class, appId));
    }

    public void addEnvVar(Integer appId, EnvVar envVar) {
        var app = appRepository
            .findByIdAndUser_Username(appId, userContext.getUsername())
            .orElseThrow(() -> new ResourceNotFoundException(App.class, appId));

        app.addEnvVar(envVar);
        appRepository.save(app);
    }

    public void deleteEnvVar(Integer appId, String key) {
        var app = appRepository
            .findByIdAndUser_Username(appId, userContext.getUsername())
            .orElseThrow(() -> new ResourceNotFoundException(App.class, appId));

        app.deleteEnvVar(key);
        appRepository.save(app);
    }

    public void applyEnvVarSnapshot(App app, List<EnvVar> snapshotVars) {
        for (EnvVar snapshotVar : snapshotVars) {
            app.getEnvVars().removeIf(e ->
                e.getName().equals(snapshotVar.getName())
            );
            app.getEnvVars().add(snapshotVar);
        }

        appRepository.save(app);
    }

    public void deleteAppFromDb(Integer appId) {
        appRepository.deleteById(appId);
    }

    public List<AppDatabase> getAppDatabases(Integer appId) {
        return appDatabaseRepository.findAllByAppIdAndAppUserUsername(
            appId,
            userContext.getUsername()
        );
    }
}
