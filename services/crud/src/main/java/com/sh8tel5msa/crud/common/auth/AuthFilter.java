package com.sh8tel5msa.crud.common.auth;

import com.sh8tel5msa.crud.common.logging.CorrelationIdContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.filter.OncePerRequestFilter;

@Slf4j
@Component
public class AuthFilter extends OncePerRequestFilter {

    private final RestClient restClient;
    private final UserContext userContext;

    public AuthFilter(RestClient.Builder restClientBuilder, UserContext userContext) {
        this.restClient = restClientBuilder.build();
        this.userContext = userContext;
    }

    @Value("${auth.service.auth-url}")
    private String AUTH_URL;

    @Override
    protected void doFilterInternal(
        HttpServletRequest request,
        HttpServletResponse response,
        FilterChain filterChain
    ) throws ServletException, IOException {
        String authHeader = request.getHeader("Authorization");

        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7);
            authenticateExternally(token);
        }

        filterChain.doFilter(request, response);
    }

    private void authenticateExternally(String token) {
        try {
            var response = restClient
                .get()
                .uri(AUTH_URL)
                .header("Authorization", "Bearer " + token)
                .header(
                    CorrelationIdContext.CORRELATION_ID_HEADER,
                    CorrelationIdContext.getOrCreate()
                )
                .retrieve()
                .toEntity(
                    new ParameterizedTypeReference<Map<String, Object>>() {}
                );

            if (
                response.getStatusCode().is2xxSuccessful() &&
                response.getBody() != null
            ) {
                Object dataObject = response.getBody().get("data");
                if (dataObject instanceof Map<?, ?> dataMap) {
                    Object usernameObject = dataMap.get("userName");
                    if (usernameObject instanceof String username) {
                        var auth = new UsernamePasswordAuthenticationToken(
                            username,
                            null,
                            List.of(new SimpleGrantedAuthority("ROLE_USER"))
                        );

                        SecurityContextHolder.getContext().setAuthentication(
                            auth
                        );

                        userContext.setUsername(username);
                    }
                }
            }
        } catch (Exception e) {
            log.atError()
                .setMessage("Authentication verification failed")
                .addKeyValue("action", "auth_verification_failed")
                .addKeyValue("endpoint", AUTH_URL)
                .addKeyValue("error", e.getMessage())
                .setCause(e)
                .log();
            SecurityContextHolder.clearContext();
        }
    }

    @Override
    protected boolean shouldNotFilterAsyncDispatch() {
        // Return false to force Spring to authenticate async container dispatches
        return false;
    }
}
