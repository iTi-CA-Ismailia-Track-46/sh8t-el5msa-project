package com.sh8tel5msa.crud.common.terminal;

public record GetConnectionUrlRequestDto(
    String userId,
    String podName,
    String namespace
) {}
