package com.sh8tel5msa.crud.common.auth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@RequiredArgsConstructor
public class AuthFilter extends OncePerRequestFilter {

    private final RestClient restClient = RestClient.builder().build();
    private final UserContext userContext;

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
                .retrieve()
                .toEntity(
                    new ParameterizedTypeReference<Map<String, Object>>() {}
                );

            if (
                response.getStatusCode().is2xxSuccessful() &&
                response.getBody() != null
            ) {
                Map<String, Object> data = (Map<String, Object>) response
                    .getBody()
                    .get("data");
                String username = (String) data.get("userName");

                var auth = new UsernamePasswordAuthenticationToken(
                    username,
                    null,
                    List.of(new SimpleGrantedAuthority("ROLE_USER"))
                );

                SecurityContextHolder.getContext().setAuthentication(auth);

                userContext.setUsername(username);
            }
        } catch (Exception e) {
            logger.error(
                "Failed to authenticate token with external server",
                e
            );
            SecurityContextHolder.clearContext();
        }
    }
}
