package local.socialnetwork.shared.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when a requested comment cannot be found.
 */
public class CommentNotFoundException extends ApiException {

    public CommentNotFoundException(String message) {
        super(HttpStatus.NOT_FOUND, "COMMENT_NOT_FOUND", message);
    }
}
