package com.sh8tel5msa.crud.apps;

import com.sh8tel5msa.crud.apps.deployments.Deployment;
import com.sh8tel5msa.crud.apps.envvars.EnvVar;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface AppMapper {
    // Apps
    AppDto toDto(App entity);

    // Deployments
    DeploymentDto toDto(Deployment entity);

    // Env Vars
    EnvVarDto toDto(EnvVar entity);
    EnvVar fromDto(EnvVarDto dto);
}
