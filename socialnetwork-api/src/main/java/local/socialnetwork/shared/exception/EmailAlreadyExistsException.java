package local.socialnetwork.shared.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when registration is attempted with an email address that is already in use.
 */
public class EmailAlreadyExistsException extends ApiException {

    public EmailAlreadyExistsException(String message) {
        super(HttpStatus.CONFLICT, "EMAIL_ALREADY_EXISTS", message);
    }
}
