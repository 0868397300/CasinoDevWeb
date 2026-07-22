package sopvn.demo.auth.exception;

public class ActiveLoginExistsException extends RuntimeException {

    private final String channel;

    public ActiveLoginExistsException(String channel) {
        super("Tài khoản này đang đăng nhập trên "
                + ("MOBILE".equalsIgnoreCase(channel) ? "điện thoại" : "website")
                + " hoặc thiết bị khác. Vui lòng đăng xuất phiên đang dùng trước khi đăng nhập lại.");
        this.channel = channel;
    }

    public String getChannel() {
        return channel;
    }
}
