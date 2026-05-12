package com.sh8tel5msa.crud.apps.pipeline;

import com.sh8tel5msa.crud.apps.EnvVarDto;
import java.util.List;

public record DeployRequest(
    String git_url,
    String git_branch,
    // Nullable
    String commit_sha,
    String app_name,
    Integer app_port,
    List<EnvVarDto> env_vars
) {}
