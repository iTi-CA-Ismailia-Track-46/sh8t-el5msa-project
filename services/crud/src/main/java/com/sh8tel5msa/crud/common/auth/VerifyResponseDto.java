package com.sh8tel5msa.crud.common.auth;

public record VerifyResponseDto(Integer statusCode, String message, User data) {
    public record User(String userName) {}
}
