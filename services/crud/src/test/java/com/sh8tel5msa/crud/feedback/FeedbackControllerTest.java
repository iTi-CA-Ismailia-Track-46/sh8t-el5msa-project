package com.sh8tel5msa.crud.feedback;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sh8tel5msa.crud.common.auth.UserContext;
import com.sh8tel5msa.crud.github.GitHubService;
import com.sh8tel5msa.crud.github.dto.InternalGithubReportPostRequest;
import com.sh8tel5msa.crud.github.dto.InternalGithubReportPostRequest.LabelEnum;
import com.sh8tel5msa.crud.integration.BaseIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

class FeedbackControllerTest extends BaseIntegrationTest {

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private GitHubService gitHubService;

    @Test
    @WithMockUser(username = "testuser")
    void submitFeedback_WithBugReport_ShouldCallGitHubService()
        throws Exception {
        when(userContext.getUsername()).thenReturn("testuser");
        SubmitFeedbackDto req = new SubmitFeedbackDto(
            "Bug Title",
            "Bug Description",
            FeedbackType.BUG_REPORT,
            1,
            "wefhweiugnwieguheuiri"
        );

        mockMvc
            .perform(
                post("/feedback")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(req))
            )
            .andExpect(status().isOk());

        ArgumentCaptor<InternalGithubReportPostRequest> captor =
            ArgumentCaptor.forClass(InternalGithubReportPostRequest.class);
        verify(gitHubService).submitReport(any(), captor.capture());

        Integer appId = 1;
        InternalGithubReportPostRequest capturedRequest = captor.getValue();
        assert "Bug Title".equals(capturedRequest.getTitle());
        assert "Bug Description".equals(capturedRequest.getDescription());
        assert LabelEnum.BUG == capturedRequest.getLabel();
        assert appId.equals(capturedRequest.getAppId());
    }

    @Test
    @WithMockUser(username = "testuser")
    void submitFeedback_WithFeatureRequest_ShouldCallGitHubService()
        throws Exception {
        when(userContext.getUsername()).thenReturn("testuser");
        SubmitFeedbackDto req = new SubmitFeedbackDto(
            "Feature Title",
            "Feature Description",
            FeedbackType.FEATURE_REQUEST,
            1,
            "fwfhwegje84ht9g3g"
        );

        mockMvc
            .perform(
                post("/feedback")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(req))
            )
            .andExpect(status().isOk());

        ArgumentCaptor<InternalGithubReportPostRequest> captor =
            ArgumentCaptor.forClass(InternalGithubReportPostRequest.class);
        verify(gitHubService).submitReport(any(), captor.capture());

        Integer appId = 1;
        InternalGithubReportPostRequest capturedRequest = captor.getValue();
        assert "Feature Title".equals(capturedRequest.getTitle());
        assert "Feature Description".equals(capturedRequest.getDescription());
        assert LabelEnum.FEATURE_REQUEST == capturedRequest.getLabel();
        assert appId.equals(capturedRequest.getAppId());
    }
}
