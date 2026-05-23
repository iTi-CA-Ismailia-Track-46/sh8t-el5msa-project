package com.sh8tel5msa.crud.github;

import java.util.List;

record GetRepositoriesItemDto(String repoUrl, String branch) {}

public record GetRepositoriesDto(
    Boolean success,
    List<GetRepositoriesItemDto> repositories
) {}
