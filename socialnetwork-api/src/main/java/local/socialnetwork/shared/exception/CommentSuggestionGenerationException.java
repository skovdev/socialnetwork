package local.socialnetwork.shared.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when the AI provider fails to generate reply suggestions for a comment.
 */
public class CommentSuggestionGenerationException extends ApiException {

    public CommentSuggestionGenerationException(String message) {
        super(HttpStatus.SERVICE_UNAVAILABLE, "COMMENT_SUGGESTION_GENERATION_FAILED", message);
    }

    public CommentSuggestionGenerationException(String message, Throwable cause) {
        super(HttpStatus.SERVICE_UNAVAILABLE, "COMMENT_SUGGESTION_GENERATION_FAILED", message, cause);
    }

    @Override
    public String getClientDetail() {
        return "Could not generate reply suggestions right now. Please try again later.";
    }
}
