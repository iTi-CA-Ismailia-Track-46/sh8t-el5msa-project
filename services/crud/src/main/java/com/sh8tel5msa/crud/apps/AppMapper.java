package com.sh8tel5msa.crud.apps;

import com.sh8tel5msa.crud.apps.deployments.Deployment;
import com.sh8tel5msa.crud.apps.envvars.EnvVar;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface AppMapper {
    // Apps
    AppDto toDto(App entity);

    // Critical to set (especially envVars) as it will duplicate creating the env var and not assign appId to it
    @Mapping(target = "envVars", ignore = true)
    @Mapping(target = "deployments", ignore = true)
    @Mapping(target = "user", ignore = true)
    App fromDto(AppDto dto);

    @Mapping(target = "envVars", ignore = true)
    @Mapping(target = "deployments", ignore = true)
    @Mapping(target = "user", ignore = true)
    App fromDto(CreateAppDto dto);

    // Deployments
    DeploymentDto toDto(Deployment entity);

    // Env Vars
    EnvVarDto toDto(EnvVar entity);
    EnvVar fromDto(EnvVarDto dto);
}
