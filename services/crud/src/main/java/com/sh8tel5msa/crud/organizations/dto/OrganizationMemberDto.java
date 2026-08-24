package com.sh8tel5msa.crud.organizations.dto;

import java.time.Instant;

public record OrganizationMemberDto(
    Integer id,
    Integer userId,
    String username,
    String githubUsername,
    String githubAvatarUrl,
    boolean admin,
    Instant joinedAt
) {}
