package com.sh8tel5msa.crud.organizations.dto;

import java.time.Instant;
import java.util.List;

public record OrganizationDto(
    Integer id,
    String name,
    Integer createdByUserId,
    String createdByUsername,
    boolean isAdmin,
    List<OrganizationMemberDto> members,
    Instant createdAt,
    Instant updatedAt
) {}
