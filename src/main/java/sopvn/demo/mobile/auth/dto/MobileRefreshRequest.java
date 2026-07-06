package sopvn.demo.mobile.auth.dto;

public record MobileRefreshRequest(
        String refreshToken,
        String refresh_token,
        String deviceFingerprint,
        String platform
) {
    public String normalizedRefreshToken() {
        if (refreshToken != null && !refreshToken.isBlank()) {
            return refreshToken.trim();
        }
        return refresh_token == null ? null : refresh_token.trim();
    }
}
