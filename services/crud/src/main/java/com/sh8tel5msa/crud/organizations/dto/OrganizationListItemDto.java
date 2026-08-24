package com.sh8tel5msa.crud.organizations.dto;

import java.time.Instant;

public record OrganizationListItemDto(
    Integer id,
    String name,
    Integer createdByUserId,
    String createdByUsername,
    boolean isAdmin,
    int memberCount,
    int appCount,
    int databaseCount,
    Instant createdAt
) {}
