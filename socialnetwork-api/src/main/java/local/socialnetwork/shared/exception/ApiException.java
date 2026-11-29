package local.socialnetwork.shared.exception;

import lombok.Getter;

import org.springframework.http.HttpStatus;

/**
 * Base class for application exceptions that map to a specific HTTP error response. Each subclass
 * declares its own status and {@code errorCode}, so {@link local.socialnetwork.shared.exception.handler.GlobalExceptionHandler}
 * can translate all of them with a single handler instead of one method per exception.
 */
@Getter
public abstract class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String errorCode;

    protected ApiException(HttpStatus status, String errorCode, String message) {
        super(message);
        this.status = status;
        this.errorCode = errorCode;
    }

    protected ApiException(HttpStatus status, String errorCode, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
        this.errorCode = errorCode;
    }

    /**
     * The {@code detail} sent to the client. Defaults to the exception message; override it when the
     * message holds internal details the client must not see.
     */
    public String getClientDetail() {
        return getMessage();
    }
}
