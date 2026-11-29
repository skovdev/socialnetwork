package local.socialnetwork.shared.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when a caller attempts to modify or delete a post they do not own.
 */
public class PostAccessDeniedException extends ApiException {

    public PostAccessDeniedException(String message) {
        super(HttpStatus.FORBIDDEN, "POST_ACCESS_DENIED", message);
    }
}
