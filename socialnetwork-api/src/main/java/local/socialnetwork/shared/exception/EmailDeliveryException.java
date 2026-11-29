package local.socialnetwork.shared.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when an outgoing email fails to be delivered.
 */
public class EmailDeliveryException extends ApiException {

    public EmailDeliveryException(String message, Throwable cause) {
        super(HttpStatus.SERVICE_UNAVAILABLE, "EMAIL_DELIVERY_FAILED", message, cause);
    }

    @Override
    public String getClientDetail() {
        return "Email delivery failed. Please try again later.";
    }
}
