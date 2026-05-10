package com.sh8tel5msa.crud.apps;

import com.sh8tel5msa.crud.apps.deployments.Deployment;
import com.sh8tel5msa.crud.apps.envvars.EnvVar;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface AppMapper {
    // Apps
    AppDto toDto(App entity);
    App fromDto(AppDto dto);
    App fromDto(CreateAppDto dto);

    // @Mapping(target = "envVars", ignore = true)
    // @Mapping(target = "deployments", ignore = true)
    // @Mapping(target = "user", ignore = true)

    // Deployments
    DeploymentDto toDto(Deployment entity);

    // Env Vars
    EnvVarDto toDto(EnvVar entity);
    EnvVar fromDto(EnvVarDto dto);
}
