package local.socialnetwork.shared.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when a token is presented after its expiration time.
 */
public class TokenExpiredException extends ApiException {

    public TokenExpiredException(String message) {
        super(HttpStatus.GONE, "TOKEN_EXPIRED", message);
    }
}
