package com.sh8tel5msa.crud.common.momiji;

import com.fasterxml.jackson.annotation.JsonProperty;

public record DeployResponse(
    @JsonProperty("job_name") String jobName,
    DeployStatus status
) {}
