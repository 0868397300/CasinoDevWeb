package sopvn.demo.auth.exception;

/**
 * Thrown when attempting to register a user with an existing username/email/phone.
 */
public class DuplicateUserException extends RuntimeException {

    private final String field;

    public DuplicateUserException(String field, String message) {
        super(message);
        this.field = field;
    }

    public String getField() {
        return field;
    }
}
