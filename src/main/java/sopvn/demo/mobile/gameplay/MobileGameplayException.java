package sopvn.demo.mobile.gameplay;

public class MobileGameplayException extends RuntimeException {

    private final int statusCode;

    public MobileGameplayException(int statusCode, String message) {
        super(message);
        this.statusCode = statusCode;
    }

    public int getStatusCode() {
        return statusCode;
    }
}