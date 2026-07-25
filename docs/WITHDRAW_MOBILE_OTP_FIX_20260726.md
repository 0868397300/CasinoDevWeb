# Mobile Withdraw + OTP Fix (2026-07-26)

Updated backend files so the mobile withdrawal controller and independent withdrawal-PIN attempt tracking compile and work with the OTP database patch.

## Main fixes

- Added `MobileWithdrawApiController` and all required response/request DTO records.
- Added repository methods for recent withdrawal requests and paginated history filters.
- Added `UserCredentialsRepository.findByIdForUpdate(...)` with a pessimistic write lock.
- Added `WithdrawPasswordAttemptService` using `REQUIRES_NEW` so failed PIN attempts remain stored when withdrawal creation rolls back.
- Added `WithdrawClientService.createWithdrawRequestWithOtp(...)`.
- Added OTP `purpose`, `attemptCount`, request ID, resend time, and purpose-aware verification.
- Removed the incorrect behavior that replaced the user's login password hash with the generated OTP.
- Updated Website password/withdraw OTP verification to specify the correct OTP purpose.

## Required database columns

The Core database must contain:

- `core.otp_requests.purpose NVARCHAR(30) NOT NULL`
- `core.otp_requests.attempt_count INT NOT NULL`
- the allowed-purpose check constraint from the supplied Core SQL patch.

## Rebuild

In Spring Tool Suite:

1. `Project > Clean...`
2. Select `CasinoWeb` and clean it.
3. Run the Spring Boot application again.
