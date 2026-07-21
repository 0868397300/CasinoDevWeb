package sopvn.demo.mobile.account.dto;

public record MobileBankSaveRequest(
        String bankAccountName,
        String bankCode,
        String bankAccountNo
) {
}
