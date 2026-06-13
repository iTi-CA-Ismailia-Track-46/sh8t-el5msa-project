package com.sh8tel5msa.crud.common.auth;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

@HttpExchange(url = "${auth.service.server-url}")
public interface AuthService {
    @GetExchange("/auth/verify")
    ResponseEntity<VerifyResponseDto> verify(
        @RequestHeader("x-correlation-id") String correlationId,
        @RequestHeader("authorization") String bearerToken
    );
}
