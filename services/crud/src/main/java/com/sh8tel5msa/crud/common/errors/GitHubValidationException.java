package com.sh8tel5msa.crud.common.errors;

import lombok.Getter;
import org.springframework.beans.factory.annotation.Value;

@Getter
public class GitHubValidationException extends RuntimeException {

    @Value("${github.app-creation-url}")
    private String appCreationUrl;

    public GitHubValidationException(String msg) {
        super(msg);
    }
}
