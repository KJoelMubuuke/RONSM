package com.learningplatform.restapi.http;

import com.learningplatform.accounts.api.TooManySignInAttemptsException;
import com.learningplatform.content.api.FileStorageNotConfiguredException;
import com.learningplatform.sharedkernel.AccessDeniedException;
import com.learningplatform.sharedkernel.ConflictException;
import com.learningplatform.sharedkernel.NotFoundException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;

/**
 * Turns the exceptions every module uses into HTTP statuses, with an RFC 9457 problem detail as the body
 * ({@code type}, {@code title}, {@code status}, {@code detail}, {@code instance}):
 * <pre>
 * IllegalArgumentException   400 Bad Request    the request breaks a rule: a bad value or a missing field
 * AccessDeniedException      401 Unauthorized   not signed in, or the credentials are wrong
 *                            403 Forbidden      signed in, but the role is not allowed to do this
 * NotFoundException         404 Not Found
 * ConflictException          409 Conflict       e.g. the contact already has an account
 * IllegalStateException      409 Conflict       the resource is not in a state that allows this step
 * TooManySignInAttempts...   429 Too Many Requests, with Retry-After: sign-in is paused for this contact (A-47)
 * </pre>
 * The use cases never see HTTP: this table is the only place statuses are chosen.
 */
@RestControllerAdvice
class ApiExceptionHandler {

    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail badRequest(IllegalArgumentException exception) {
        return problem(HttpStatus.BAD_REQUEST, exception);
    }

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ProblemDetail> accessDenied(AccessDeniedException exception, WebRequest request) {
        if (SignedInActorResolver.isSignedIn(request)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(problem(HttpStatus.FORBIDDEN, exception));
        }
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .header(HttpHeaders.WWW_AUTHENTICATE, "Bearer")
                .body(problem(HttpStatus.UNAUTHORIZED, exception));
    }

    @ExceptionHandler(NotFoundException.class)
    ProblemDetail notFound(NotFoundException exception) {
        return problem(HttpStatus.NOT_FOUND, exception);
    }

    @ExceptionHandler({ConflictException.class, IllegalStateException.class})
    ProblemDetail conflict(RuntimeException exception) {
        return problem(HttpStatus.CONFLICT, exception);
    }

    /** SRS 7.3, A-47. */
    @ExceptionHandler(TooManySignInAttemptsException.class)
    ResponseEntity<ProblemDetail> tooManyAttempts(TooManySignInAttemptsException exception) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(Math.max(1, exception.remaining().toSeconds())))
                .body(problem(HttpStatus.TOO_MANY_REQUESTS, exception));
    }

    /** Uploading or opening a file before the platform has file storage (A-37). */
    @ExceptionHandler(FileStorageNotConfiguredException.class)
    ProblemDetail storageNotConfigured(FileStorageNotConfiguredException exception) {
        return problem(HttpStatus.SERVICE_UNAVAILABLE, exception);
    }

    private static ProblemDetail problem(HttpStatus status, RuntimeException exception) {
        return ProblemDetail.forStatusAndDetail(status, exception.getMessage());
    }
}
