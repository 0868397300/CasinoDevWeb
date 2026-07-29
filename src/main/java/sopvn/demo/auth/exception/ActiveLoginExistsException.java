package sopvn.demo.auth.exception;

public class ActiveLoginExistsException extends RuntimeException {

    private final String channel;

    public ActiveLoginExistsException(String channel) {
        super("This account is currently logged in on "
                + ("MOBILE".equalsIgnoreCase(channel) ? "a mobile device" : "the website")
                + " or another device. Please log out of the active session before logging in again.");
        this.channel = channel;
    }

    public String getChannel() {
        return channel;
    }
}