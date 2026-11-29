package local.socialnetwork.shared.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when a resend-verification request is made for an account that is already active.
 */
public class AccountAlreadyVerifiedException extends ApiException {
    public AccountAlreadyVerifiedException(String message) {
        super(HttpStatus.CONFLICT, "ACCOUNT_ALREADY_VERIFIED", message);
    }
}
