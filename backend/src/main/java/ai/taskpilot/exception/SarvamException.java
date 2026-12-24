package ai.taskpilot.exception;

import org.springframework.http.HttpStatus;

public class SarvamException extends ApiException {

    public SarvamException(HttpStatus status, String errorCode, String message) {
        super(status, errorCode, message);
    }

    public SarvamException(HttpStatus status, String errorCode, String message, Throwable cause) {
        super(status, errorCode, message);
        initCause(cause);
    }
}
