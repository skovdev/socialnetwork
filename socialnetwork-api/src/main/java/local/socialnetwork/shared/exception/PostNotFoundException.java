package local.socialnetwork.shared.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when a requested post cannot be found.
 */
public class PostNotFoundException extends ApiException {

    public PostNotFoundException(String message) {
        super(HttpStatus.NOT_FOUND, "POST_NOT_FOUND", message);
    }
}
