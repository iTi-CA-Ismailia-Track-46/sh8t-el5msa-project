package com.sh8tel5msa.crud.common.github;

public record VerifyResponse(
    boolean success,
    // On success: true
    String commitSha,
    // On success: false
    String error
) {}
