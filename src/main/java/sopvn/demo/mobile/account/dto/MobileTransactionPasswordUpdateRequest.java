package sopvn.demo.mobile.account.dto;

public record MobileTransactionPasswordUpdateRequest(
        String currentPassword,
        String newPassword,
        String confirmPassword
) {
}
