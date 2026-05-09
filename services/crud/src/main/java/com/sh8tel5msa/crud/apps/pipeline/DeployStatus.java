package com.sh8tel5msa.crud.apps.pipeline;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.annotation.JsonTypeInfo.As;
import com.fasterxml.jackson.annotation.JsonTypeInfo.Id;

@JsonTypeInfo(use = Id.NAME, include = As.PROPERTY, property = "type")
@JsonSubTypes(
    {
        @JsonSubTypes.Type(
            name = "building",
            value = DeployStatus.Building.class
        ),
        @JsonSubTypes.Type(
            name = "deploying",
            value = DeployStatus.Deploying.class
        ),
        @JsonSubTypes.Type(
            name = "running",
            value = DeployStatus.Running.class
        ),
        @JsonSubTypes.Type(name = "failed", value = DeployStatus.Failed.class),
    }
)
public sealed interface DeployStatus {
    public record Building() implements DeployStatus {}

    public record Deploying() implements DeployStatus {}

    public record Running(String url) implements DeployStatus {}

    public record Failed(String reason) implements DeployStatus {}
}
