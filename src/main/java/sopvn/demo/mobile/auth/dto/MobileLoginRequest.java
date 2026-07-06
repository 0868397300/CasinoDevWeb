package sopvn.demo.mobile.auth.dto;

public record MobileLoginRequest(
        String loginKey,
        String password,
        String deviceFingerprint,
        String platform
) {}
