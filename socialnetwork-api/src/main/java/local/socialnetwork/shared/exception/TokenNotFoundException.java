package local.socialnetwork.shared.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when a requested token cannot be found.
 */
public class TokenNotFoundException extends ApiException {

    public TokenNotFoundException(String message) {
        super(HttpStatus.NOT_FOUND, "TOKEN_NOT_FOUND", message);
    }
}
