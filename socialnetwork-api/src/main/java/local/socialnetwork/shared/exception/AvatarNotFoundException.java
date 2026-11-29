package local.socialnetwork.shared.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when a requested user avatar cannot be found.
 */
public class AvatarNotFoundException extends ApiException {

    public AvatarNotFoundException(String message) {
        super(HttpStatus.NOT_FOUND, "AVATAR_NOT_FOUND", message);
    }
}