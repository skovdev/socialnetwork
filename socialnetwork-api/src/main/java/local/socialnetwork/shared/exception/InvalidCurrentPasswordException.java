package local.socialnetwork.shared.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when the supplied current password does not match the stored hash.
 */
public class InvalidCurrentPasswordException extends ApiException {
    public InvalidCurrentPasswordException(String message) {
        super(HttpStatus.BAD_REQUEST, "INVALID_CURRENT_PASSWORD", message);
    }
}
