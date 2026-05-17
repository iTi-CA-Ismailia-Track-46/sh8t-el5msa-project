package com.sh8tel5msa.crud.common.dto;

import jakarta.validation.constraints.NotNull;
import java.util.List;
import org.springframework.data.domain.Page;

public record PaginatedResponse<T>(
    @NotNull List<T> content,
    @NotNull Long totalElements,
    @NotNull Integer totalPages,
    @NotNull Integer pageNumber,
    @NotNull Integer pageSize,
    @NotNull Boolean isLast,
    @NotNull Boolean isFirst
) {
    public static <T> PaginatedResponse<T> from(Page<T> page) {
        return new PaginatedResponse<>(
            page.getContent(),
            page.getTotalElements(),
            page.getTotalPages(),
            page.getNumber(),
            page.getSize(),
            page.isLast(),
            page.isFirst()
        );
    }
}
