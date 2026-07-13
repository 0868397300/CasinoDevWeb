# Withdrawal protection completed

Implemented without changing the database schema:

- Base withdrawal quota: 3 requests/day.
- Each numeric VIP level adds one request/day.
- Maximum: 15 requests/day.
- Bank account number accepts digits only (6-30 digits), validated in UI and backend.
- Every successful deposit creates a 1x wagering requirement based on the CHIP actually credited.
- Bets before a deposit and surplus bets before a future deposit do not unlock that future deposit.
- Existing promotion wagering requirements remain mandatory.
- Final validation runs again while holding a pessimistic lock on the user's wallet row.

See `HUONG_DAN_TEST_GIOI_HAN_RUT_VIP_CUOC_1X.txt` for detailed testing.
