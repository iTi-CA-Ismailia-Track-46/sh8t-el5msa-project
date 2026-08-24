package com.sh8tel5msa.crud.organizations.dto;

import jakarta.validation.constraints.NotBlank;

public record AddMemberDto(
    @NotBlank(message = "Username or email is required")
    String username
) {}
