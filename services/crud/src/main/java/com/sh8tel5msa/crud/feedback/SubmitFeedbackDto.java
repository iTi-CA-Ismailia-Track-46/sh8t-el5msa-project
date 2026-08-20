package com.sh8tel5msa.crud.feedback;

import jakarta.validation.constraints.NotBlank;
import org.jetbrains.annotations.NotNull;

public record SubmitFeedbackDto(
    @NotBlank String title,
    @NotBlank String description,
    @NotNull FeedbackType feedbackType,
    Integer appId,
    String reportCorrelationId
) {}
