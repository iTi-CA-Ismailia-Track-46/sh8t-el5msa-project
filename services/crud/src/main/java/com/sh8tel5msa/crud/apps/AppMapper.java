package com.sh8tel5msa.crud.apps;

import com.sh8tel5msa.crud.apps.deployments.Deployment;
import com.sh8tel5msa.crud.apps.dto.AppDto;
import com.sh8tel5msa.crud.apps.dto.CreateAppDto;
import com.sh8tel5msa.crud.apps.dto.DeploymentDto;
import com.sh8tel5msa.crud.apps.dto.EnvVarDto;
import com.sh8tel5msa.crud.apps.envvars.EnvVar;
import com.sh8tel5msa.crud.common.pipeline.AppConfig;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;

@Mapper(componentModel = "spring")
public interface AppMapper {
    // Apps
    AppDto toDto(App entity);

    @Mapping(target = "envVars", ignore = true)
    @Mapping(target = "deployments", ignore = true)
    @Mapping(target = "user", ignore = true)
    @Mapping(target = "appType", ignore = true)
    @Mapping(target = "port", ignore = true)
    @Mapping(target = "buildCommand", ignore = true)
    @Mapping(target = "outDir", ignore = true)
    @Mapping(target = "currentJobName", ignore = true)
    @Mapping(target = "currentSha", ignore = true)
    App fromDto(AppDto dto);

    @Mapping(target = "envVars", ignore = true)
    @Mapping(target = "deployments", ignore = true)
    @Mapping(target = "user", ignore = true)
    @Mapping(target = "port", source = "dto", qualifiedByName = "mapPort")
    @Mapping(
        target = "buildCommand",
        source = "dto",
        qualifiedByName = "mapBuildCommand"
    )
    @Mapping(target = "outDir", source = "dto", qualifiedByName = "mapOutDir")
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "url", ignore = true)
    @Mapping(target = "currentJobName", ignore = true)
    @Mapping(target = "currentSha", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    App fromDto(CreateAppDto dto);

    // Deployments
    DeploymentDto toDto(Deployment entity);

    // Env Vars
    EnvVarDto toDto(EnvVar entity);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "app", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    EnvVar fromDto(EnvVarDto dto);

    @Named("mapPort")
    default Integer mapPort(CreateAppDto dto) {
        if (dto.appConfig() instanceof AppConfig.ServerConfig serverConfig) {
            return serverConfig.port();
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

    @Named("mapOutDir")
    default String mapOutDir(CreateAppDto dto) {
        if (dto.appConfig() instanceof AppConfig.StaticConfig staticConfig) {
            return staticConfig.outputDir();
        }
        return null;
    }
}
