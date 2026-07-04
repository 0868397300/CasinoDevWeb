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

    @Value("${app.otp.email.enabled:false}")
    private boolean emailEnabled;

    @Value("${app.otp.sms.enabled:false}")
    private boolean smsEnabled;

    @Value("${app.otp.from:no-reply@gaminghub.local}")
    private String from;

    @Value("${app.otp.smtp.host:smtp.gmail.com}")
    private String smtpHost;

    @Value("${app.otp.smtp.port:587}")
    private int smtpPort;

    @Value("${app.otp.smtp.username:}")
    private String smtpUsername;

    @Value("${app.otp.smtp.password:}")
    private String smtpPassword;

    @Value("${app.otp.smtp.auth:true}")
    private boolean smtpAuth;

    @Value("${app.otp.smtp.starttls:true}")
    private boolean smtpStartTls;

    public DeliveryResult send(UserEntity user, String channel, String otp, String purposeText) {
        if ("EMAIL".equalsIgnoreCase(channel)) {
            return sendEmail(user, otp, purposeText);
        }

        if ("SMS".equalsIgnoreCase(channel)) {
            return sendSms(user, otp, purposeText);
        }

        throw new IllegalArgumentException("Kênh OTP không hợp lệ.");
    }

    private DeliveryResult sendEmail(UserEntity user, String otp, String purposeText) {
        String email = user.getEmail();

        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("Tài khoản chưa có email để nhận OTP.");
        }

        if (!emailEnabled) {

            System.out.println("================================");
            System.out.println("OTP TEST");
            System.out.println("User : " + user.getUsername());
            System.out.println("Email: " + email);
            System.out.println("OTP  : " + otp);
            System.out.println("================================");

            return new DeliveryResult(
                    false,
                    "EMAIL",
                    maskEmail(email),
                    otp,
                    "OTP test mode"
            );
        }

        if (isBlank(smtpHost) || smtpPort <= 0 || isBlank(smtpUsername) || isBlank(smtpPassword)) {
            throw new IllegalStateException("Chưa cấu hình SMTP đầy đủ. Cần app.otp.smtp.host, port, username, password trong application-local.properties.");
        }

        try {
            sendSmtp(email.trim(), otp, purposeText);
            return new DeliveryResult(
                    true,
                    "EMAIL",
                    maskEmail(email),
                    null,
                    "Đã gửi OTP đến email " + maskEmail(email) + ". Mã có hiệu lực trong 5 phút."
            );
        } catch (MessagingException ex) {
            throw new IllegalStateException("Không gửi được OTP qua email: " + rootMessage(ex), ex);
        }
    }

    private void sendSmtp(String to, String otp, String purposeText) throws MessagingException {
        Properties props = new Properties();
        props.put("mail.smtp.host", smtpHost);
        props.put("mail.smtp.port", String.valueOf(smtpPort));
        props.put("mail.smtp.auth", String.valueOf(smtpAuth));
        props.put("mail.smtp.starttls.enable", String.valueOf(smtpStartTls));
        props.put("mail.smtp.connectiontimeout", "10000");
        props.put("mail.smtp.timeout", "10000");
        props.put("mail.smtp.writetimeout", "10000");

        Session session = Session.getInstance(props, new Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(smtpUsername, smtpPassword);
            }
        });

        MimeMessage message = new MimeMessage(session);
        message.setFrom(new InternetAddress(resolveFromAddress()));
        message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(to, false));
        message.setSubject("GamingHub - Mã OTP xác minh", "UTF-8");
        message.setText(buildEmailBody(otp, purposeText), "UTF-8");

        Transport.send(message);
    }

    private DeliveryResult sendSms(UserEntity user, String otp, String purposeText) {
        String phone = user.getPhone();

        if (phone == null || phone.isBlank()) {
            throw new IllegalArgumentException("Tài khoản chưa có số điện thoại để nhận OTP.");
        }

        if (!smsEnabled) {
            throw new IllegalStateException("SMS OTP thật chưa được cấu hình gateway. Hiện tính năng OTP thật đang hỗ trợ Email SMTP.");
        }

        throw new IllegalStateException("SMS gateway chưa được nối. Hãy dùng kênh EMAIL để nhận OTP thật.");
    }

    private String buildEmailBody(String otp, String purposeText) {
        return """
                  GamingHub

            Mật khẩu tạm thời của bạn là:

            %s

            Vui lòng sử dụng mật khẩu này để đăng nhập.

            Sau khi đăng nhập, bạn có thể đổi mật khẩu trong phần Account Settings nếu muốn.

            Nếu bạn không yêu cầu đặt lại mật khẩu, vui lòng liên hệ quản trị viên.
                """.formatted(otp, purposeText);
    }

    private String resolveFromAddress() {
        if (!isBlank(from) && from.contains("@")) {
            return from.trim();
        }
        return smtpUsername.trim();
    }

    private String maskEmail(String email) {
        int at = email.indexOf("@");

        if (at <= 1) {
            return "***" + (at >= 0 ? email.substring(at) : "");
        }

        return email.charAt(0) + "***" + email.substring(at);
    }

    private String maskPhone(String phone) {
        String p = phone.trim();

        if (p.length() <= 4) {
            return "****";
        }

        return "******" + p.substring(p.length() - 4);
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private String rootMessage(Throwable ex) {
        Throwable cur = ex;
        while (cur.getCause() != null) {
            cur = cur.getCause();
        }
        return cur.getMessage() == null ? ex.getMessage() : cur.getMessage();
    }

    public record DeliveryResult(
            boolean realSent,
            String channel,
            String receiver,
            String devCode,
            String message
    ) {
    }
}
