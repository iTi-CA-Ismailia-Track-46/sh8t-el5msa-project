package com.sh8tel5msa.crud.common.errors;

import com.sh8tel5msa.crud.common.logging.CorrelationIdContext;
import jakarta.servlet.http.HttpServletRequest;
import java.util.HashMap;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleSoftwareEngineerNotFound(
        ResourceNotFoundException ex,
        HttpServletRequest request
    ) {
        log.warn(
            "action=error_response status=404 path={} message={}",
            request.getRequestURI(),
            ex.getMessage()
        );
        var problem = buildProblemDetail(
            HttpStatus.NOT_FOUND,
            ex.getMessage(),
            request
        );

        return new ResponseEntity<>(problem, HttpStatus.NOT_FOUND);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> handleValidationExceptions(
        MethodArgumentNotValidException ex,
        HttpServletRequest request
    ) {
        Map<String, String> fieldErrors = new HashMap<>();
        ex.getBindingResult()
            .getAllErrors()
            .forEach(error -> {
                String fieldName = ((FieldError) error).getField();
                String errorMessage = error.getDefaultMessage();
                fieldErrors.put(fieldName, errorMessage);
            });

        log.warn(
            "action=error_response status=422 path={} errors={}",
            request.getRequestURI(),
            fieldErrors
        );
        var problem = buildProblemDetail(
            HttpStatus.UNPROCESSABLE_CONTENT,
            "Validation failed",
            request
        );
        problem.setProperty("fieldErrors", fieldErrors);

        return new ResponseEntity<>(problem, HttpStatus.UNPROCESSABLE_CONTENT);
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ProblemDetail> handleBadCredentialsException(
        BadCredentialsException ex,
        HttpServletRequest request
    ) {
        log.warn(
            "action=error_response status=401 path={} message={}",
            request.getRequestURI(),
            ex.getMessage()
        );
        var problem = buildProblemDetail(
            HttpStatus.UNAUTHORIZED,
            ex.getMessage(),
            request
        );

        return new ResponseEntity<>(problem, HttpStatus.UNAUTHORIZED);
    }

    @ExceptionHandler(AuthorizationDeniedException.class)
    public ResponseEntity<ProblemDetail> handleAuthDeniedException(
        AuthorizationDeniedException ex,
        HttpServletRequest request
    ) {
        log.warn(
            "action=error_response status=403 path={} message={}",
            request.getRequestURI(),
            ex.getMessage()
        );
        var problem = buildProblemDetail(
            HttpStatus.FORBIDDEN,
            ex.getMessage(),
            request
        );

        return new ResponseEntity<>(problem, HttpStatus.FORBIDDEN);
    }

    @ExceptionHandler(ResourceAlreadyExistsException.class)
    public ResponseEntity<ProblemDetail> handleResourceAlreadyExists(
        ResourceAlreadyExistsException ex,
        HttpServletRequest request
    ) {
        log.warn(
            "action=error_response status=409 path={} message={}",
            request.getRequestURI(),
            ex.getMessage()
        );
        var problem = buildProblemDetail(
            HttpStatus.CONFLICT,
            ex.getMessage(),
            request
        );

        return new ResponseEntity<>(problem, HttpStatus.CONFLICT);
    }

    @ExceptionHandler(GitHubValidationException.class)
    public ResponseEntity<ProblemDetail> handleGitHubValidationException(
        GitHubValidationException ex,
        HttpServletRequest request
    ) {
        log.warn(
            "action=error_response status=400 path={} message={}",
            request.getRequestURI(),
            ex.getMessage()
        );
        var problem = buildProblemDetail(
            HttpStatus.BAD_REQUEST,
            ex.getMessage(),
            request
        );
        problem.setProperty("installationUrl", ex.getAppCreationUrl());

        return new ResponseEntity<>(problem, HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> catchAll(
        Exception ex,
        HttpServletRequest request
    ) {
        log.error(
            "action=unexpected_error_occurred method={} path={} error_type={} message={}",
            request.getMethod(),
            request.getRequestURI(),
            ex.getClass().getSimpleName(),
            ex.getMessage(),
            ex // This logs the full stack trace
        );

        var problem = buildProblemDetail(
            HttpStatus.INTERNAL_SERVER_ERROR,
            "An unexpected error occurred. Please contact support with the correlation ID.",
            request
        );

        return new ResponseEntity<>(problem, HttpStatus.INTERNAL_SERVER_ERROR);
    }

    private ProblemDetail buildProblemDetail(
        HttpStatus status,
        String detail,
        HttpServletRequest request
    ) {
        var problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(status.getReasonPhrase());
        problem.setProperty("path", request.getRequestURI());
        problem.setProperty(
            "correlationId",
            CorrelationIdContext.getOrCreate()
        );
        return problem;
    }
}
