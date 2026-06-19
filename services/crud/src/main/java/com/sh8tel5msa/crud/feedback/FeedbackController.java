package com.sh8tel5msa.crud.feedback;

import com.sh8tel5msa.crud.common.auth.UserContext;
import com.sh8tel5msa.crud.common.logging.CorrelationIdContext;
import com.sh8tel5msa.crud.github.GitHubService;
import com.sh8tel5msa.crud.github.dto.InternalGithubReportPostRequest;
import com.sh8tel5msa.crud.github.dto.InternalGithubReportPostRequest.LabelEnum;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequestMapping(
    value = "/feedback",
    produces = MediaType.APPLICATION_JSON_VALUE
)
@RequiredArgsConstructor
@Tag(name = "Feedback", description = "Feedback submission management")
public class FeedbackController {

    private final UserContext userContext;
    private final GitHubService gitHubService;

    @PostMapping
    @Operation(
        summary = "Submit Feedback",
        description = "Submits user feedback to GitHub service"
    )
    @ApiResponses(
        value = {
            @ApiResponse(
                responseCode = "200",
                description = "Successfully sent feedback"
            ),
            @ApiResponse(
                responseCode = "401",
                description = "Unauthorized",
                content = @Content
            ),
        }
    )
    public void submitFeedback(@RequestBody SubmitFeedbackDto req) {
        log.atInfo()
            .setMessage("Submitting user feedback")
            .addKeyValue("action", "submit_feedback")
            .addKeyValue("username", userContext.getUsername())
            .log();

        var label = switch (req.feedbackType()) {
            case BUG_REPORT -> LabelEnum.BUG;
            case FEATURE_REQUEST -> LabelEnum.FEATURE_REQUEST;
        };

        var githubRequest = new InternalGithubReportPostRequest(
            req.title(),
            req.description(),
            label,
            userContext.getUsername()
        );

        githubRequest.setAppId(req.appId());
        githubRequest.setReportCorrelationId(req.reportCorrelationId());

        gitHubService.submitReport(
            CorrelationIdContext.getOrCreate(),
            githubRequest
        );

        log.atInfo()
            .setMessage("Submitted user feedback")
            .addKeyValue("action", "submit_feedback_success")
            .addKeyValue("username", userContext.getUsername())
            .log();
    }
}
