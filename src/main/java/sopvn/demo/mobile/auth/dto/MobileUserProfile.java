package sopvn.demo.mobile.auth.dto;

import java.time.OffsetDateTime;

public record MobileUserProfile(
        long id,
        String username,
        String email,
        String phone,
        String status,
        String roleCode,
        OffsetDateTime lastLoginAt
) {}
