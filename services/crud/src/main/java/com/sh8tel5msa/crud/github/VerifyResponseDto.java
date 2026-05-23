package com.sh8tel5msa.crud.github;

public record VerifyResponseDto(
    boolean success,
    // On success: true
    String commitSha,
    String commitMessage,
    String authorName,
    String authorAvatarUrl,
    // On success: false
    String error
) {}
