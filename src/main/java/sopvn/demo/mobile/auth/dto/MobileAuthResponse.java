package sopvn.demo.mobile.auth.dto;

import java.time.OffsetDateTime;
import java.util.UUID;

public record MobileAuthResponse(
        String accessToken,
        String refreshToken,
        String access_token,
        String refresh_token,
        long expiresInSeconds,
        OffsetDateTime expiresAt,
        UUID deviceId,
        MobileUserProfile user
) {
    public static MobileAuthResponse of(String accessToken,
                                        String refreshToken,
                                        long expiresInSeconds,
                                        OffsetDateTime expiresAt,
                                        UUID deviceId,
                                        MobileUserProfile user) {
        return new MobileAuthResponse(
                accessToken,
                refreshToken,
                accessToken,
                refreshToken,
                expiresInSeconds,
                expiresAt,
                deviceId,
                user
        );
    }
}
