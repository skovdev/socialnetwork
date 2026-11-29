package local.socialnetwork.shared.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when a single-use token has already been consumed.
 */
public class TokenAlreadyUsedException extends ApiException {

    public TokenAlreadyUsedException(String message) {
        super(HttpStatus.GONE, "TOKEN_ALREADY_USED", message);
    }
}
