package local.socialnetwork.shared.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when an uploaded avatar file fails content or format validation.
 */
public class InvalidAvatarFileException extends ApiException {

    public InvalidAvatarFileException(String message) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, "INVALID_AVATAR_FILE", message);
    }
}