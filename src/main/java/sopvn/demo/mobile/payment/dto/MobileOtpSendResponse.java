package sopvn.demo.mobile.payment.dto;

import java.time.LocalDateTime;
import java.util.UUID;

public record MobileOtpSendResponse(
        UUID requestId,
        String channel,
        LocalDateTime expiresAt,
        LocalDateTime resendAvailableAt,
        String message,
        String devCode
) {
}
