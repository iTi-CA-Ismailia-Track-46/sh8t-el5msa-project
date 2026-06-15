package com.sh8tel5msa.crud.apps.dto;

import jakarta.validation.constraints.NotBlank;

public record GetTerminalDto(@NotBlank String connectionUrl) {}
