package local.socialnetwork.shared.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when the AI provider fails to generate post content.
 */
public class PostContentGenerationException extends ApiException {

    public PostContentGenerationException(String message) {
        super(HttpStatus.SERVICE_UNAVAILABLE, "POST_CONTENT_GENERATION_FAILED", message);
    }

    public PostContentGenerationException(String message, Throwable cause) {
        super(HttpStatus.SERVICE_UNAVAILABLE, "POST_CONTENT_GENERATION_FAILED", message, cause);
    }

    @Override
    public String getClientDetail() {
        return "Could not generate post content right now. Please try again later.";
    }
}
