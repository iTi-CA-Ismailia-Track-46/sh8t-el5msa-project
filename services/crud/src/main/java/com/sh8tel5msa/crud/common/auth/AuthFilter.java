package com.sh8tel5msa.crud.common.auth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class AuthFilter extends OncePerRequestFilter {

    private final RestTemplate restTemplate = new RestTemplate();

    @Value("${app.auth.server-url}")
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

            try {
                var headers = new HttpHeaders();
                headers.setBearerAuth(token);

                var entity = new HttpEntity<String>(headers);

                var verifyResponse = restTemplate.exchange(
                    AUTH_URL,
                    HttpMethod.GET,
                    entity,
                    Map.class
                );

                if (
                    verifyResponse.getStatusCode().is2xxSuccessful() &&
                    !verifyResponse.getBody().isEmpty()
                ) {
                    Map<String, Object> data = (Map<
                        String,
                        Object
                    >) verifyResponse.getBody().get("data");
                    String username = (String) data.get("userName");

                    var authorities = List.of(
                        new SimpleGrantedAuthority("ROLE_USER")
                    );
                    var auth = new UsernamePasswordAuthenticationToken(
                        username,
                        null,
                        authorities
                    );

                    SecurityContextHolder.getContext().setAuthentication(auth);
                }
            } catch (Exception e) {}
        }

        filterChain.doFilter(request, response);
    }
}
