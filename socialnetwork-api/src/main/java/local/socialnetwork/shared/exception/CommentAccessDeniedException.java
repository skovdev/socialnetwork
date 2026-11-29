package local.socialnetwork.shared.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when a caller attempts to modify or delete a comment they do not own.
 */
public class CommentAccessDeniedException extends ApiException {

    public CommentAccessDeniedException(String message) {
        super(HttpStatus.FORBIDDEN, "COMMENT_ACCESS_DENIED", message);
    }
}
