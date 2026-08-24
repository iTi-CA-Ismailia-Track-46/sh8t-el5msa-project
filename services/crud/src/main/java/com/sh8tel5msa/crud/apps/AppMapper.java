package com.sh8tel5msa.crud.apps;

import com.sh8tel5msa.crud.apps.deployments.Deployment;
import com.sh8tel5msa.crud.apps.dto.AppDto;
import com.sh8tel5msa.crud.apps.dto.CreateAppDto;
import com.sh8tel5msa.crud.apps.dto.DeploymentDto;
import com.sh8tel5msa.crud.apps.dto.EnvVarDto;
import com.sh8tel5msa.crud.apps.dto.UpdateAppDto;
import com.sh8tel5msa.crud.apps.envvars.EnvVar;
import com.sh8tel5msa.crud.common.momiji.AppConfig;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;

@Mapper(componentModel = "spring")
public interface AppMapper {
    // Apps
    @Mapping(
        target = "appConfig",
        source = "entity",
        qualifiedByName = "mapAppConfig"
    )
    @Mapping(target = "organizationId", source = "entity.organization.id")
    @Mapping(target = "organizationName", source = "entity.organization.name")
    AppDto toDto(App entity);

    // Relations
    @Mapping(target = "envVars", ignore = true)
    @Mapping(target = "deployments", ignore = true)
    @Mapping(target = "user", ignore = true)

    // App config
    @Mapping(target = "port", source = "dto", qualifiedByName = "mapPort")
    @Mapping(
        target = "buildCommand",
        source = "dto",
        qualifiedByName = "mapBuildCommand"
    )
    @Mapping(
        target = "dockerfilePath",
        source = "dto",
        qualifiedByName = "mapDockerfilePath"
    )
    @Mapping(target = "outDir", source = "dto", qualifiedByName = "mapOutDir")
    @Mapping(
        target = "imageRef",
        source = "dto",
        qualifiedByName = "mapImageRef"
    )
    @Mapping(
        target = "repoUrl",
        source = "dto",
        qualifiedByName = "mapRepoUrlFromApp"
    )
    @Mapping(
        target = "branch",
        source = "dto",
        qualifiedByName = "mapBranchFromApp"
    )
    @Mapping(
        target = "rootDirectory",
        source = "dto",
        qualifiedByName = "mapRootDirectoryFromApp"
    )
    // Auto-filled by pipeline service
    App fromDto(AppDto dto);

    // Relations
    @Mapping(target = "envVars", ignore = true)
    @Mapping(target = "deployments", ignore = true)
    @Mapping(target = "user", ignore = true)

    // Mapped from AppConfig
    @Mapping(target = "port", source = "dto", qualifiedByName = "mapPort")
    @Mapping(
        target = "repoUrl",
        source = "dto",
        qualifiedByName = "mapRepoUrlFromCreate"
    )
    @Mapping(
        target = "branch",
        source = "dto",
        qualifiedByName = "mapBranchFromCreate"
    )
    @Mapping(
        target = "rootDirectory",
        source = "dto",
        qualifiedByName = "mapRootDirectoryFromCreate"
    )
    @Mapping(
        target = "buildCommand",
        source = "dto",
        qualifiedByName = "mapBuildCommand"
    )
    @Mapping(
        target = "dockerfilePath",
        source = "dto",
        qualifiedByName = "mapDockerfilePath"
    )
    @Mapping(target = "outDir", source = "dto", qualifiedByName = "mapOutDir")
    @Mapping(
        target = "imageRef",
        source = "dto",
        qualifiedByName = "mapImageRef"
    )
    // Auto-filled by pipeline service
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "url", ignore = true)

    // Auto-filled by db
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "id", ignore = true)
    App fromDto(CreateAppDto dto);

    // Relations
    @Mapping(target = "envVars", ignore = true)
    @Mapping(target = "deployments", ignore = true)
    @Mapping(target = "user", ignore = true)

    // Auto-filled by pipeline service
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "url", ignore = true)

    // Auto-filled by db
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "id", ignore = true)

    // Unneeded fields
    @Mapping(target = "appName", ignore = true)
    @Mapping(target = "repoUrl", ignore = true)
    @Mapping(target = "appType", ignore = true)
    App fromDto(UpdateAppDto dto);

    // Deployments
    DeploymentDto toDto(Deployment entity);

    // Env Vars
    default EnvVarDto toDto(EnvVar entity) {
        if (entity == null) {
            return null;
        }
        String value = entity.getIsSecret() ? "[secret]" : entity.getValue();
        return new EnvVarDto(entity.getName(), value, entity.getIsSecret());
    }

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "app", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "isSecret", constant = "false")
    EnvVar fromDto(EnvVarDto dto);

    @Named("mapAppConfig")
    default AppConfig mapAppConfig(App entity) {
        if (entity == null || entity.getAppType() == null) {
            return null;
        }
        return switch (entity.getAppType()) {
            case SERVER -> new AppConfig.ServerConfig(
                entity.getPort(),
                entity.getDockerfilePath(),
                entity.getRepoUrl(),
                entity.getBranch(),
                null,
                entity.getRootDirectory()
            );
            case STATIC -> new AppConfig.StaticConfig(
                entity.getBuildCommand(),
                entity.getOutDir(),
                entity.getRepoUrl(),
                entity.getBranch(),
                null,
                entity.getRootDirectory()
            );
            case DOCKER_IMAGE -> new AppConfig.DockerImageConfig(
                entity.getPort(),
                entity.getImageRef()
            );
        };
    }

    @Named("mapPort")
    default Integer mapPort(CreateAppDto dto) {
        if (dto.appConfig() instanceof AppConfig.ServerConfig serverConfig) {
            return serverConfig.port();
        } else if (
            dto.appConfig() instanceof
                AppConfig.DockerImageConfig dockerImageConfig
        ) {
            return dockerImageConfig.port();
        }
        return null;
    }

    @Named("mapPort")
    default Integer mapPort(AppDto dto) {
        if (dto.appConfig() instanceof AppConfig.ServerConfig serverConfig) {
            return serverConfig.port();
        } else if (
            dto.appConfig() instanceof
                AppConfig.DockerImageConfig dockerImageConfig
        ) {
            return dockerImageConfig.port();
        }
        return null;
    }

    @Named("mapBuildCommand")
    default String mapBuildCommand(CreateAppDto dto) {
        if (dto.appConfig() instanceof AppConfig.StaticConfig staticConfig) {
            return staticConfig.buildCommand();
        }
        return null;
    }

    @Named("mapBuildCommand")
    default String mapBuildCommand(AppDto dto) {
        if (dto.appConfig() instanceof AppConfig.StaticConfig staticConfig) {
            return staticConfig.buildCommand();
        }
        return null;
    }

    @Named("mapDockerfilePath")
    default String mapDockerfilePath(CreateAppDto dto) {
        if (dto.appConfig() instanceof AppConfig.ServerConfig serverConfig) {
            return serverConfig.dockerfilePath();
        }
        return null;
    }

    @Named("mapDockerfilePath")
    default String mapDockerfilePath(AppDto dto) {
        if (dto.appConfig() instanceof AppConfig.ServerConfig serverConfig) {
            return serverConfig.dockerfilePath();
        }
        return null;
    }

    @Named("mapOutDir")
    default String mapOutDir(CreateAppDto dto) {
        if (dto.appConfig() instanceof AppConfig.StaticConfig staticConfig) {
            return staticConfig.outputDir();
        }
        return null;
    }

    @Named("mapOutDir")
    default String mapOutDir(AppDto dto) {
        if (dto.appConfig() instanceof AppConfig.StaticConfig staticConfig) {
            return staticConfig.outputDir();
        }
        return null;
    }

    @Named("mapImageRef")
    default String mapImageRef(CreateAppDto dto) {
        if (
            dto.appConfig() instanceof
                AppConfig.DockerImageConfig dockerImageConfig
        ) {
            return dockerImageConfig.imageRef();
        }
        return null;
    }

    @Named("mapImageRef")
    default String mapImageRef(AppDto dto) {
        if (
            dto.appConfig() instanceof
                AppConfig.DockerImageConfig dockerImageConfig
        ) {
            return dockerImageConfig.imageRef();
        }
        return null;
    }

    @Named("mapRepoUrlFromCreate")
    default String mapRepoUrlFromCreate(CreateAppDto dto) {
        if (dto.appConfig() instanceof AppConfig.ServerConfig serverConfig) {
            return serverConfig.gitUrl();
        } else if (
            dto.appConfig() instanceof AppConfig.StaticConfig staticConfig
        ) {
            return staticConfig.gitUrl();
        }
        return null;
    }

    @Named("mapBranchFromCreate")
    default String mapBranchFromCreate(CreateAppDto dto) {
        if (dto.appConfig() instanceof AppConfig.ServerConfig serverConfig) {
            return serverConfig.gitBranch();
        } else if (
            dto.appConfig() instanceof AppConfig.StaticConfig staticConfig
        ) {
            return staticConfig.gitBranch();
        }
        return null;
    }

    @Named("mapRootDirectoryFromCreate")
    default String mapRootDirectoryFromCreate(CreateAppDto dto) {
        if (dto.appConfig() instanceof AppConfig.ServerConfig serverConfig) {
            return serverConfig.rootDirectory();
        } else if (
            dto.appConfig() instanceof AppConfig.StaticConfig staticConfig
        ) {
            return staticConfig.rootDirectory();
        }
        return null;
    }

    @Named("mapRepoUrlFromApp")
    default String mapRepoUrlFromApp(AppDto dto) {
        if (dto.appConfig() instanceof AppConfig.ServerConfig serverConfig) {
            return serverConfig.gitUrl();
        } else if (
            dto.appConfig() instanceof AppConfig.StaticConfig staticConfig
        ) {
            return staticConfig.gitUrl();
        }
        return null;
    }

    @Named("mapBranchFromApp")
    default String mapBranchFromApp(AppDto dto) {
        if (dto.appConfig() instanceof AppConfig.ServerConfig serverConfig) {
            return serverConfig.gitBranch();
        } else if (
            dto.appConfig() instanceof AppConfig.StaticConfig staticConfig
        ) {
            return staticConfig.gitBranch();
        }
        return null;
    }

    @Named("mapRootDirectoryFromApp")
    default String mapRootDirectoryFromApp(AppDto dto) {
        if (dto.appConfig() instanceof AppConfig.ServerConfig serverConfig) {
            return serverConfig.rootDirectory();
        } else if (
            dto.appConfig() instanceof AppConfig.StaticConfig staticConfig
        ) {
            return staticConfig.rootDirectory();
        }
        return null;
    }
}
