package com.sh8tel5msa.crud.github;

record GitHubUserDto(String name, String avatarUrl, String type) {}

public record GetUserResponseDto(Boolean success, GitHubUserDto user) {}
