package local.socialnetwork.shared.exception;

/**
 * Thrown when a caller exceeds the allowed number of login attempts for a given
 * username within the configured rate-limit window.
 */
public class TooManyLoginAttemptsException extends RateLimitExceededException {

    public TooManyLoginAttemptsException(String message, long retryAfterSeconds) {
        super("TOO_MANY_LOGIN_ATTEMPTS", message, retryAfterSeconds);
    }
}
