# Mission Rewards - Website + Admin + Mobile API

## Database used
- `promo.missions`: mission configuration.
- `promo.mission_progress`: progress per user and per period.
- `payment.deposit_orders`: successful deposits.
- `CasinoSimPlatform_History.game.bets`, `game.game_rounds`, `game.bet_items`: valid wager and win progress.
- `wallet.wallet_ledger_entries`: mission reward credits.
- Existing `game.leaderboards` and `game.leaderboard_entries`: leaderboard rewards.

## User functions
- `/me/rewards`: separate tabs for Missions, Leaderboard rewards and Promotions.
- Fixed CHIP mission rewards.
- Lucky spin mission reward between configured minimum and maximum.
- Deposit + wager missions, including wager restricted to one game.

## Admin
- `/admin/promotions/missions`
- Create, edit, activate/deactivate and delete missions.
- Configure period, deposit target, wager target, game, fixed reward or lucky-spin range.
- View user progress and force-complete progress for testing/support.

## Mobile API
- `GET /api/mobile/me/rewards`
- `POST /api/mobile/me/rewards/missions/{progressId}/claim`
- `POST /api/mobile/me/rewards/leaderboard/{progressId}/claim`

Run both SQL patches before testing the feature.
