package local.socialnetwork.shared.exception.handler;

import local.socialnetwork.shared.exception.SelfFollowException;
import local.socialnetwork.shared.exception.UserNotFoundException;
import local.socialnetwork.shared.exception.TokenExpiredException;
import local.socialnetwork.shared.exception.PostNotFoundException;
import local.socialnetwork.shared.exception.CommentNotFoundException;
import local.socialnetwork.shared.exception.PostAccessDeniedException;
import local.socialnetwork.shared.exception.TooManyAiRequestsException;
import local.socialnetwork.shared.exception.CommentAccessDeniedException;
import local.socialnetwork.shared.exception.InvalidCommentParentException;
import local.socialnetwork.shared.exception.PostContentGenerationException;
import local.socialnetwork.shared.exception.CommentSuggestionGenerationException;

import org.springframework.dao.DataIntegrityViolationException;

import local.socialnetwork.shared.exception.TokenNotFoundException;
import local.socialnetwork.shared.exception.EmailDeliveryException;
import local.socialnetwork.shared.exception.AvatarNotFoundException;
import local.socialnetwork.shared.exception.TokenAlreadyUsedException;
import local.socialnetwork.shared.exception.InvalidAvatarFileException;
import local.socialnetwork.shared.exception.EmailAlreadyExistsException;
import local.socialnetwork.shared.exception.AccountNotVerifiedException;
import local.socialnetwork.shared.exception.TooManyLoginAttemptsException;
import local.socialnetwork.shared.exception.UsernameAlreadyExistsException;
import local.socialnetwork.shared.exception.InvalidCurrentPasswordException;
import local.socialnetwork.shared.exception.AccountAlreadyVerifiedException;
import local.socialnetwork.shared.exception.InvalidJwtAuthenticationException;

import lombok.extern.slf4j.Slf4j;

import org.springframework.orm.ObjectOptimisticLockingFailureException;

import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;

import org.springframework.security.authentication.BadCredentialsException;

import org.springframework.security.core.userdetails.UsernameNotFoundException;

import org.springframework.validation.FieldError;

import org.springframework.web.HttpMediaTypeNotSupportedException;

import org.springframework.web.bind.MethodArgumentNotValidException;

import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * Centralised exception-to-HTTP-response mapping. All error responses use
 * {@code application/problem+json} (RFC 7807) with an {@code errorCode} extension property.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ProblemDetail> handleDataIntegrity(DataIntegrityViolationException ex) {
        log.warn("Data integrity violation: {}", ex.getMostSpecificCause().getMessage());
        return problem(HttpStatus.CONFLICT, "CONFLICT", "A resource with the same unique field already exists.");
    }

    @ExceptionHandler(UsernameAlreadyExistsException.class)
    public ResponseEntity<ProblemDetail> handleUsernameAlreadyExists(UsernameAlreadyExistsException ex) {
        log.warn("Username conflict: {}", ex.getMessage());
        return problem(HttpStatus.CONFLICT, "USERNAME_ALREADY_EXISTS", ex.getMessage());
    }

    @ExceptionHandler(EmailAlreadyExistsException.class)
    public ResponseEntity<ProblemDetail> handleEmailAlreadyExists(EmailAlreadyExistsException ex) {
        log.warn("Email conflict: {}", ex.getMessage());
        return problem(HttpStatus.CONFLICT, "EMAIL_ALREADY_EXISTS", ex.getMessage());
    }

    @ExceptionHandler(EmailDeliveryException.class)
    public ResponseEntity<ProblemDetail> handleEmailDelivery(EmailDeliveryException ex) {
        log.error("Email delivery failed: {}", ex.getMessage(), ex);
        return problem(HttpStatus.SERVICE_UNAVAILABLE, "EMAIL_DELIVERY_FAILED",
                "Email delivery failed. Please try again later.");
    }

    @ExceptionHandler(InvalidJwtAuthenticationException.class)
    public ResponseEntity<ProblemDetail> handleInvalidJwt(InvalidJwtAuthenticationException ex) {
        log.warn("Invalid JWT: {}", ex.getMessage());
        return problem(HttpStatus.UNAUTHORIZED, "INVALID_TOKEN", "Invalid or expired token.");
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ProblemDetail> handleBadCredentials(BadCredentialsException ex) {
        log.warn("Bad credentials: {}", ex.getMessage());
        return problem(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Invalid username or password.");
    }

    @ExceptionHandler(UsernameNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleUsernameNotFound(UsernameNotFoundException ex) {
        log.warn("Username not found: {}", ex.getMessage());
        return problem(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Invalid username or password.");
    }

    @ExceptionHandler(TooManyLoginAttemptsException.class)
    public ResponseEntity<ProblemDetail> handleTooManyLoginAttempts(TooManyLoginAttemptsException ex) {
        log.warn("Login rate limit exceeded: {}", ex.getMessage());
        var problemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS, ex.getMessage());
        problemDetail.setProperty("errorCode", "TOO_MANY_LOGIN_ATTEMPTS");
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(ex.getRetryAfterSeconds()))
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problemDetail);
    }

    @ExceptionHandler(TooManyAiRequestsException.class)
    public ResponseEntity<ProblemDetail> handleTooManyAiRequests(TooManyAiRequestsException ex) {
        log.warn("AI rate limit exceeded: {}", ex.getMessage());
        var problemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS, ex.getMessage());
        problemDetail.setProperty("errorCode", "TOO_MANY_AI_REQUESTS");
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(ex.getRetryAfterSeconds()))
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problemDetail);
    }

    @ExceptionHandler(AccountNotVerifiedException.class)
    public ResponseEntity<ProblemDetail> handleAccountNotVerified(AccountNotVerifiedException ex) {
        log.warn("Account not verified: {}", ex.getMessage());
        return problem(HttpStatus.FORBIDDEN, "ACCOUNT_NOT_VERIFIED", ex.getMessage());
    }

    @ExceptionHandler(AccountAlreadyVerifiedException.class)
    public ResponseEntity<ProblemDetail> handleAccountAlreadyVerified(AccountAlreadyVerifiedException ex) {
        log.warn("Account already verified: {}", ex.getMessage());
        return problem(HttpStatus.CONFLICT, "ACCOUNT_ALREADY_VERIFIED", ex.getMessage());
    }

    @ExceptionHandler(InvalidCurrentPasswordException.class)
    public ResponseEntity<ProblemDetail> handleInvalidCurrentPassword(InvalidCurrentPasswordException ex) {
        log.warn("Invalid current password: {}", ex.getMessage());
        return problem(HttpStatus.BAD_REQUEST, "INVALID_CURRENT_PASSWORD", ex.getMessage());
    }

    @ExceptionHandler(UserNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleUserNotFound(UserNotFoundException ex) {
        log.warn("User not found: {}", ex.getMessage());
        return problem(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", ex.getMessage());
    }

    @ExceptionHandler(TokenNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleTokenNotFound(TokenNotFoundException ex) {
        log.warn("Token not found: {}", ex.getMessage());
        return problem(HttpStatus.NOT_FOUND, "TOKEN_NOT_FOUND", ex.getMessage());
    }

    @ExceptionHandler(TokenExpiredException.class)
    public ResponseEntity<ProblemDetail> handleTokenExpired(TokenExpiredException ex) {
        log.warn("Token expired: {}", ex.getMessage());
        return problem(HttpStatus.GONE, "TOKEN_EXPIRED", ex.getMessage());
    }

    @ExceptionHandler(TokenAlreadyUsedException.class)
    public ResponseEntity<ProblemDetail> handleTokenAlreadyUsed(TokenAlreadyUsedException ex) {
        log.warn("Token already used: {}", ex.getMessage());
        return problem(HttpStatus.GONE, "TOKEN_ALREADY_USED", ex.getMessage());
    }

    @ExceptionHandler(InvalidAvatarFileException.class)
    public ResponseEntity<ProblemDetail> handleInvalidAvatarFile(InvalidAvatarFileException ex) {
        log.warn("Invalid avatar file: {}", ex.getMessage());
        return problem(HttpStatus.UNPROCESSABLE_ENTITY, "INVALID_AVATAR_FILE", ex.getMessage());
    }

    @ExceptionHandler(AvatarNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleAvatarNotFound(AvatarNotFoundException ex) {
        log.warn("Avatar not found: {}", ex.getMessage());
        return problem(HttpStatus.NOT_FOUND, "AVATAR_NOT_FOUND", ex.getMessage());
    }

    @ExceptionHandler(PostNotFoundException.class)
    public ResponseEntity<ProblemDetail> handlePostNotFound(PostNotFoundException ex) {
        log.warn("Post not found: {}", ex.getMessage());
        return problem(HttpStatus.NOT_FOUND, "POST_NOT_FOUND", ex.getMessage());
    }

    @ExceptionHandler(PostAccessDeniedException.class)
    public ResponseEntity<ProblemDetail> handlePostAccessDenied(PostAccessDeniedException ex) {
        log.warn("Post access denied: {}", ex.getMessage());
        return problem(HttpStatus.FORBIDDEN, "POST_ACCESS_DENIED", ex.getMessage());
    }

    @ExceptionHandler(SelfFollowException.class)
    public ResponseEntity<ProblemDetail> handleSelfFollow(SelfFollowException ex) {
        log.warn("Self-follow attempt: {}", ex.getMessage());
        return problem(HttpStatus.BAD_REQUEST, "SELF_FOLLOW_NOT_ALLOWED", ex.getMessage());
    }

    @ExceptionHandler(CommentNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleCommentNotFound(CommentNotFoundException ex) {
        log.warn("Comment not found: {}", ex.getMessage());
        return problem(HttpStatus.NOT_FOUND, "COMMENT_NOT_FOUND", ex.getMessage());
    }

    @ExceptionHandler(CommentAccessDeniedException.class)
    public ResponseEntity<ProblemDetail> handleCommentAccessDenied(CommentAccessDeniedException ex) {
        log.warn("Comment access denied: {}", ex.getMessage());
        return problem(HttpStatus.FORBIDDEN, "COMMENT_ACCESS_DENIED", ex.getMessage());
    }

    @ExceptionHandler(InvalidCommentParentException.class)
    public ResponseEntity<ProblemDetail> handleInvalidCommentParent(InvalidCommentParentException ex) {
        log.warn("Invalid comment parent: {}", ex.getMessage());
        return problem(HttpStatus.BAD_REQUEST, "INVALID_COMMENT_PARENT", ex.getMessage());
    }

    @ExceptionHandler(CommentSuggestionGenerationException.class)
    public ResponseEntity<ProblemDetail> handleCommentSuggestionGeneration(CommentSuggestionGenerationException ex) {
        log.error("Comment suggestion generation failed: {}", ex.getMessage(), ex);
        return problem(HttpStatus.SERVICE_UNAVAILABLE, "COMMENT_SUGGESTION_GENERATION_FAILED",
                "Could not generate reply suggestions right now. Please try again later.");
    }

    @ExceptionHandler(PostContentGenerationException.class)
    public ResponseEntity<ProblemDetail> handlePostContentGeneration(PostContentGenerationException ex) {
        log.error("Post content generation failed: {}", ex.getMessage(), ex);
        return problem(HttpStatus.SERVICE_UNAVAILABLE, "POST_CONTENT_GENERATION_FAILED",
                "Could not generate post content right now. Please try again later.");
    }

    /**
     * Handles an invalid request parameter value (e.g. an unrecognised enum constant) that Spring
     * could not convert to the target type.
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ProblemDetail> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        log.warn("Invalid request parameter '{}': {}", ex.getName(), ex.getMessage());
        return problem(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED",
                "Invalid value for parameter '" + ex.getName() + "'.");
    }

    /**
     * Collects all field-level validation failures from {@code @Valid} into a single response.
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> handleValidation(MethodArgumentNotValidException ex) {
        var errors = ex.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .toList();
        log.warn("Validation failed: {}", errors, ex);
        var problemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Validation failed");
        problemDetail.setProperty("errorCode", "VALIDATION_FAILED");
        problemDetail.setProperty("errors", errors);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problemDetail);
    }

    /**
     * A request body sent with a content type the endpoint does not accept (e.g. a form post to a JSON endpoint).
     */
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ProblemDetail> handleUnsupportedMediaType(HttpMediaTypeNotSupportedException ex) {
        log.warn("Unsupported content type: {}", ex.getMessage());
        return problem(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "UNSUPPORTED_MEDIA_TYPE",
                "Content type '" + ex.getContentType() + "' is not supported. Use application/json.");
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<ProblemDetail> handleOptimisticLock(ObjectOptimisticLockingFailureException ex) {
        log.warn("Concurrent modification: {}", ex.getMessage());
        return problem(HttpStatus.CONFLICT, "CONCURRENT_MODIFICATION",
                "The resource was modified by someone else. Reload it and try again.");
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleGeneral(Exception ex) {
        log.error("Unexpected error: {}", ex.getMessage(), ex);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR",
                "An unexpected error occurred. Please try again later.");
    }

    private ResponseEntity<ProblemDetail> problem(HttpStatus status, String errorCode, String detail) {
        var pd = ProblemDetail.forStatusAndDetail(status, detail);
        pd.setProperty("errorCode", errorCode);
        return ResponseEntity.status(status)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(pd);
    }
}
