package local.socialnetwork.shared.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when an operation requires a verified account but the account has not
 * completed email verification.
 */
public class AccountNotVerifiedException extends ApiException {

    public AccountNotVerifiedException(String message) {
        super(HttpStatus.FORBIDDEN, "ACCOUNT_NOT_VERIFIED", message);
    }
}
