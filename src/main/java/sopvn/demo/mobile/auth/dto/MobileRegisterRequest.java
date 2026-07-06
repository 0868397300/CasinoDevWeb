package sopvn.demo.mobile.auth.dto;

public record MobileRegisterRequest(
        String username,
        String email,
        String phone,
        String password,
        String confirmPassword,
        String deviceFingerprint,
        String platform
) {}
