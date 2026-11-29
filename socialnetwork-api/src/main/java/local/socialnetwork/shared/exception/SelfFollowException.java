package local.socialnetwork.shared.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when a user attempts to follow themselves.
 */
public class SelfFollowException extends ApiException {

    public SelfFollowException(String message) {
        super(HttpStatus.BAD_REQUEST, "SELF_FOLLOW_NOT_ALLOWED", message);
    }
}
