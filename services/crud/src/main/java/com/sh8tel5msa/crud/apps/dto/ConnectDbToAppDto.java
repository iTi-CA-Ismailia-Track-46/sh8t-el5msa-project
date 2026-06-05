package com.sh8tel5msa.crud.apps.dto;

import com.sh8tel5msa.crud.common.validation.ValidName;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ConnectDbToAppDto(
    @NotBlank @Size(max = 63) @ValidName String alias
) {}
