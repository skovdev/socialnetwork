package local.socialnetwork.shared.exception;

import lombok.Getter;

import org.springframework.http.HttpStatus;

/**
 * Base class for "too many requests" errors. The handler adds a {@code Retry-After} header from
 * {@link #getRetryAfterSeconds()}.
 */
@Getter
public abstract class RateLimitExceededException extends ApiException {

    private final long retryAfterSeconds;

    protected RateLimitExceededException(String errorCode, String message, long retryAfterSeconds) {
        super(HttpStatus.TOO_MANY_REQUESTS, errorCode, message);
        this.retryAfterSeconds = retryAfterSeconds;
    }
}
