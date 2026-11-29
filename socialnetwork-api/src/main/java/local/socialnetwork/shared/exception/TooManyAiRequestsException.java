package local.socialnetwork.shared.exception;

/**
 * Thrown when a user exceeds the allowed number of AI-backed requests within the configured window.
 */
public class TooManyAiRequestsException extends RateLimitExceededException {

    public TooManyAiRequestsException(String message, long retryAfterSeconds) {
        super("TOO_MANY_AI_REQUESTS", message, retryAfterSeconds);
    }
}
