package sopvn.demo.mobile.auth;

public class MobileAuthException extends RuntimeException {
    private final int statusCode;

    public MobileAuthException(int statusCode, String message) {
        super(message);
        this.statusCode = statusCode;
    }

    public int getStatusCode() {
        return statusCode;
    }
}
