package com.sh8tel5msa.crud.apps;

import com.sh8tel5msa.crud.apps.deployments.Deployment;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface AppMapper {
    // Apps
    AppDto toDto(App entity);

    // Deployments
    DeploymentDto toDto(Deployment entity);
}
