package local.socialnetwork.shared.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when a comment references a parent comment that is invalid, e.g. one
 * belonging to a different post.
 */
public class InvalidCommentParentException extends ApiException {

    public InvalidCommentParentException(String message) {
        super(HttpStatus.BAD_REQUEST, "INVALID_COMMENT_PARENT", message);
    }
}
