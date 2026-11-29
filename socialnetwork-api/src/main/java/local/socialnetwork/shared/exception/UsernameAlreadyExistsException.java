package local.socialnetwork.shared.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when registration is attempted with a username that is already in use.
 */
public class UsernameAlreadyExistsException extends ApiException {

    public UsernameAlreadyExistsException(String message) {
        super(HttpStatus.CONFLICT, "USERNAME_ALREADY_EXISTS", message);
    }
}
