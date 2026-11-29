package local.socialnetwork.shared.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when a JWT fails validation and cannot be used to authenticate a request.
 */
public class InvalidJwtAuthenticationException extends ApiException {

    public InvalidJwtAuthenticationException(String message) {
        super(HttpStatus.UNAUTHORIZED, "INVALID_TOKEN", message);
    }

    @Override
    public String getClientDetail() {
        return "Invalid or expired token.";
    }
}
