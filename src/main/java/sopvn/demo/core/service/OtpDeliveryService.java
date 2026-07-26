package sopvn.demo.core.service;

import jakarta.mail.Authenticator;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.PasswordAuthentication;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import sopvn.demo.core.entity.UserEntity;

import java.util.Properties;

@Service
public class OtpDeliveryService {

    @Value("${app.otp.email.enabled:false}") private boolean emailEnabled;
    @Value("${app.otp.console-fallback:false}") private boolean consoleFallback;
    @Value("${app.otp.sms.enabled:false}") private boolean smsEnabled;
    @Value("${app.otp.from:no-reply@gaminghub.local}") private String from;
    @Value("${app.otp.smtp.host:smtp.gmail.com}") private String smtpHost;
    @Value("${app.otp.smtp.port:587}") private int smtpPort;
    @Value("${app.otp.smtp.username:}") private String smtpUsername;
    @Value("${app.otp.smtp.password:}") private String smtpPassword;
    @Value("${app.otp.smtp.auth:true}") private boolean smtpAuth;
    @Value("${app.otp.smtp.starttls:true}") private boolean smtpStartTls;

    public DeliveryResult send(UserEntity user, String channel, String otp, String purposeText) {
        if ("EMAIL".equalsIgnoreCase(channel)) return sendEmail(user, otp, purposeText);
        if ("SMS".equalsIgnoreCase(channel)) return sendSms(user, otp);
        throw new IllegalArgumentException("Kênh OTP không hợp lệ.");
    }

    private DeliveryResult sendEmail(UserEntity user, String otp, String purposeText) {
        String email = user.getEmail();
        if (email == null || email.isBlank())
            throw new IllegalArgumentException("Tài khoản chưa có email để nhận OTP.");

        if (!emailEnabled) return console(user, email, otp, "OTP đang chạy ở chế độ local.");
        if (isBlank(smtpHost) || smtpPort <= 0 || isBlank(smtpUsername) || isBlank(smtpPassword)) {
            if (consoleFallback) return console(user, email, otp, "SMTP chưa đủ cấu hình; đã in OTP ra console local.");
            throw new IllegalStateException(
                    "Chưa cấu hình SMTP. Hãy đặt OTP_SMTP_USERNAME và OTP_SMTP_PASSWORD (Gmail App Password)."
            );
        }

        try {
            sendSmtp(email.trim(), otp, purposeText);
            return new DeliveryResult(true, "EMAIL", maskEmail(email), null,
                    "Đã gửi OTP đến email " + maskEmail(email) + ". Mã có hiệu lực trong 5 phút.");
        } catch (MessagingException ex) {
            String root = rootMessage(ex);
            if (root != null && (root.contains("535") || root.toLowerCase().contains("username and password not accepted"))) {
                throw new IllegalStateException(
                        "Gmail từ chối đăng nhập SMTP (535). Hãy bật xác minh 2 bước, tạo App Password mới "
                                + "và đặt vào OTP_SMTP_PASSWORD; không dùng mật khẩu Gmail thường.", ex);
            }
            if (consoleFallback) return console(user, email, otp,
                    "SMTP lỗi; đã in OTP ra console local. Chi tiết: " + root);
            throw new IllegalStateException("Không gửi được OTP qua email: " + root, ex);
        }
    }

    private void sendSmtp(String to, String otp, String purposeText) throws MessagingException {
        final String username = smtpUsername == null ? "" : smtpUsername.trim();
        // Gmail hiển thị App Password theo nhóm 4 ký tự; bỏ khoảng trắng trước khi xác thực.
        final String appPassword = smtpPassword == null ? "" : smtpPassword.replaceAll("\\s+", "");
        Properties props = new Properties();
        props.put("mail.smtp.host", smtpHost.trim());
        props.put("mail.smtp.port", String.valueOf(smtpPort));
        props.put("mail.smtp.auth", String.valueOf(smtpAuth));
        props.put("mail.smtp.starttls.enable", String.valueOf(smtpStartTls));
        props.put("mail.smtp.starttls.required", String.valueOf(smtpStartTls));
        props.put("mail.smtp.ssl.trust", smtpHost.trim());
        props.put("mail.smtp.auth.mechanisms", "LOGIN PLAIN");
        props.put("mail.smtp.connectiontimeout", "10000");
        props.put("mail.smtp.timeout", "10000");
        props.put("mail.smtp.writetimeout", "10000");

        Session session = Session.getInstance(props, new Authenticator() {
            @Override protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(username, appPassword);
            }
        });
        MimeMessage message = new MimeMessage(session);
        message.setFrom(new InternetAddress(resolveFromAddress(username)));
        message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(to, false));
        message.setSubject("GamingHub - Mã OTP xác minh", "UTF-8");
        message.setText(buildEmailBody(otp, purposeText), "UTF-8");
        Transport.send(message);
    }

    private DeliveryResult sendSms(UserEntity user, String otp) {
        if (user.getPhone() == null || user.getPhone().isBlank())
            throw new IllegalArgumentException("Tài khoản chưa có số điện thoại để nhận OTP.");
        if (!smsEnabled) throw new IllegalStateException("SMS OTP chưa được cấu hình. Hãy chọn EMAIL.");
        throw new IllegalStateException("SMS gateway chưa được nối. Hãy chọn EMAIL.");
    }

    private DeliveryResult console(UserEntity user, String email, String otp, String message) {
        System.out.println("================================");
        System.out.println("OTP LOCAL - " + user.getUsername());
        System.out.println("Email: " + email);
        System.out.println("OTP  : " + otp);
        System.out.println("================================");
        return new DeliveryResult(false, "EMAIL", maskEmail(email), otp, message);
    }

    private String buildEmailBody(String otp, String purposeText) {
        return """
                GamingHub

                Mã OTP của bạn: %s
                Mục đích: %s

                Mã có hiệu lực trong 5 phút và chỉ dùng được một lần.
                Không cung cấp mã này cho bất kỳ ai.
                Nếu bạn không thực hiện yêu cầu, hãy bỏ qua email này.
                """.formatted(otp, purposeText == null ? "Xác minh tài khoản" : purposeText);
    }

    private String resolveFromAddress(String username) {
        return !isBlank(from) && from.contains("@") ? from.trim() : username;
    }
    private String maskEmail(String email) {
        int at = email.indexOf('@');
        if (at <= 1) return "***" + (at >= 0 ? email.substring(at) : "");
        return email.charAt(0) + "***" + email.substring(at);
    }
    private boolean isBlank(String value) { return value == null || value.trim().isEmpty(); }
    private String rootMessage(Throwable ex) {
        Throwable cur = ex;
        while (cur.getCause() != null) cur = cur.getCause();
        return cur.getMessage() == null ? ex.getMessage() : cur.getMessage();
    }

    public record DeliveryResult(boolean realSent, String channel, String receiver, String devCode, String message) {}
}
