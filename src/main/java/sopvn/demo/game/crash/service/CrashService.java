package sopvn.demo.game.crash.service;

import org.springframework.context.annotation.Lazy;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sopvn.demo.core.service.WalletService;
import sopvn.demo.game.dto.GameInfo;
import sopvn.demo.game.repository.GameJdbcRepository;
import sopvn.demo.game.service.LeaderBoardService;
import sopvn.demo.wallet.exception.InsufficientChipsException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class CrashService {

    public record PlaceBetRequest(Long roundId, long stake) {}
    public record PlaceBetResponse(Long roundId, Long betId, long stake) {}
    public record CashoutRequest(long betId) {}
    public record CashoutResponse(long roundId, long betId, BigDecimal multiplier, long cashoutAmount) {}

    private static final String GAME_CODE = "CRASH_01";
    private static final String ROOM_CODE = CrashRoomLoopService.ROOM_CODE;

    private final CrashEngine crashEngine;
    private final CrashWebSocketHandler webSocketHandler;
    private final CrashRoomLoopService crashRoomLoopService;
    private final JdbcTemplate jdbcTemplate;
    private final WalletService walletService;
    private final GameJdbcRepository gameJdbcRepository;
    private final LeaderBoardService leaderBoardService;
    public CrashService(CrashEngine crashEngine,
            CrashWebSocketHandler webSocketHandler,
            @Lazy CrashRoomLoopService crashRoomLoopService,
            JdbcTemplate jdbcTemplate,
            WalletService walletService,
            GameJdbcRepository gameJdbcRepository,
            LeaderBoardService leaderBoardService) {
this.crashEngine = crashEngine;
this.webSocketHandler = webSocketHandler;
this.crashRoomLoopService = crashRoomLoopService;
this.jdbcTemplate = jdbcTemplate;
this.walletService = walletService;
this.gameJdbcRepository = gameJdbcRepository;
this.leaderBoardService = leaderBoardService;
}

    @Transactional
    public Long createAutoRound() {
        GameInfo game = gameJdbcRepository.findGameByCode(GAME_CODE);
        if (game == null) {
            throw new IllegalStateException("Không tìm thấy game " + GAME_CODE);
        }

        long roundId = gameJdbcRepository.createRound(game.id());

        jdbcTemplate.update(
                "UPDATE [CasinoSimPlatform_History].[game].[game_rounds] " +
                        "SET status=N'BETTING' WHERE id=?",
                roundId
        );

        return roundId;
    }

    @Transactional
    public BigDecimal startAutoFlight(Long roundId) {
        String serverSeed = UUID.randomUUID().toString();
        String clientSeed = "room-auto";

        BigDecimal crashPoint = crashEngine.generateCrashPoint(serverSeed, clientSeed, roundId);
        String hash = crashEngine.generateHash(serverSeed);

        Integer exists = jdbcTemplate.queryForObject(
                "SELECT COUNT(1) FROM [CasinoSimPlatform_History].[game].[crash_rounds] WHERE round_id=?",
                Integer.class,
                roundId
        );

        if (exists != null && exists > 0) {
            return jdbcTemplate.queryForObject(
                    "SELECT TOP 1 crash_point FROM [CasinoSimPlatform_History].[game].[crash_rounds] WHERE round_id=?",
                    BigDecimal.class,
                    roundId
            );
        }

        jdbcTemplate.update(
                "INSERT INTO [CasinoSimPlatform_History].[game].[crash_rounds] " +
                        "(round_id, crash_point, hash, seed, started_at, is_completed) " +
                        "VALUES (?, ?, ?, ?, ?, ?)",
                roundId,
                crashPoint,
                hash,
                serverSeed + "|" + clientSeed + "|" + roundId,
                LocalDateTime.now(),
                false
        );

        return crashPoint;
    }

    @Transactional
    public PlaceBetResponse placeBet(Long userId, PlaceBetRequest request) {
        if (request == null || request.roundId() == null || request.stake() <= 0) {
            throw new IllegalArgumentException("Dữ liệu đặt cược không hợp lệ");
        }

        if (!crashRoomLoopService.isAcceptingBets(ROOM_CODE)) {
            throw new IllegalStateException("Hiện không trong thời gian nhận cược");
        }

        Long activeRoundId = crashRoomLoopService.getCurrentRoundId(ROOM_CODE);
        if (activeRoundId == null || !activeRoundId.equals(request.roundId())) {
            throw new IllegalStateException("Round hiện tại không hợp lệ");
        }

        Integer existingBet = jdbcTemplate.queryForObject(
                "SELECT COUNT(1) FROM [CasinoSimPlatform_History].[game].[bets] WHERE round_id=? AND user_id=?",
                Integer.class,
                request.roundId(),
                userId
        );

        if (existingBet != null && existingBet > 0) {
            throw new IllegalStateException("Bạn đã đặt cược ở round này rồi");
        }

        long walletId = walletService.ensureWallet(userId);
        long balance = walletService.getAvailableBalance(walletId);
        if (balance < request.stake()) {
            throw new InsufficientChipsException(request.stake(), balance);
        }

        long betId = gameJdbcRepository.createBet(request.roundId(), userId, request.stake());

        gameJdbcRepository.createBetItemDetailed(
                betId,
                "CRASH",
                "MANUAL",
                request.stake(),
                1.0,
                0L,
                "LOSE"
        );

        walletService.debit(
                walletId,
                "CRASH_BET",
                request.stake(),
                "BET",
                betId,
                "CRASH_BET_" + betId
        );

        return new PlaceBetResponse(request.roundId(), betId, request.stake());
    }

    @Transactional
    public CashoutResponse cashout(Long userId, Long roundId, CashoutRequest request) {
        if (request == null || request.betId() <= 0) {
            throw new IllegalArgumentException("Dữ liệu cashout không hợp lệ");
        }

        CrashWebSocketHandler.CrashRoundState state = webSocketHandler.getState(ROOM_CODE);
        if (state == null || !state.isFlying()) {
            throw new IllegalStateException("Round đã kết thúc hoặc chưa bắt đầu");
        }

        if (state.getRoundId() == null || !roundId.equals(state.getRoundId())) {
            throw new IllegalStateException("Round không khớp");
        }

        BigDecimal serverMultiplier = state.getCurrentMultiplier().setScale(2, RoundingMode.DOWN);

        Long stake = jdbcTemplate.queryForObject(
                "SELECT TOP 1 total_stake " +
                        "FROM [CasinoSimPlatform_History].[game].[bets] " +
                        "WHERE id=? AND user_id=? AND round_id=?",
                Long.class,
                request.betId(),
                userId,
                roundId
        );

        if (stake == null || stake <= 0) {
            throw new IllegalStateException("Không tìm thấy cược hợp lệ");
        }

        Integer existingCashout = jdbcTemplate.queryForObject(
                "SELECT COUNT(1) FROM [CasinoSimPlatform_History].[game].[crash_cashouts] WHERE bet_id=?",
                Integer.class,
                request.betId()
        );

        if (existingCashout != null && existingCashout > 0) {
            throw new IllegalStateException("Cược này đã cashout rồi");
        }

        Long crashRoundPk = jdbcTemplate.queryForObject(
                "SELECT TOP 1 id FROM [CasinoSimPlatform_History].[game].[crash_rounds] WHERE round_id=?",
                Long.class,
                roundId
        );

        if (crashRoundPk == null) {
            throw new IllegalStateException("Không tìm thấy crash round");
        }

        long walletId = walletService.ensureWallet(userId);
        long cashoutAmount = serverMultiplier.multiply(BigDecimal.valueOf(stake)).longValue();

        jdbcTemplate.update(
                "INSERT INTO [CasinoSimPlatform_History].[game].[crash_cashouts] " +
                        "(crash_round_id, user_id, bet_id, cashout_multiplier, cashout_amount, cashout_at) " +
                        "VALUES (?, ?, ?, ?, ?, ?)",
                crashRoundPk,
                userId,
                request.betId(),
                serverMultiplier,
                cashoutAmount,
                LocalDateTime.now()
        );

        walletService.credit(
                walletId,
                "CRASH_WIN",
                cashoutAmount,
                "BET",
                request.betId(),
                "CRASH_CASHOUT_" + request.betId()
        );

        jdbcTemplate.update(
                "UPDATE [CasinoSimPlatform_History].[game].[bet_items] " +
                        "SET payout=?, result_status=N'WIN' WHERE bet_id=?",
                cashoutAmount,
                request.betId()
        );

        jdbcTemplate.update(
                "UPDATE [CasinoSimPlatform_History].[game].[bets] " +
                        "SET status=N'SETTLED', settled_at=SYSUTCDATETIME() WHERE id=?",
                request.betId()
        );
        leaderBoardService.rebuildDailyLeaderboardByPayout(GAME_CODE);
        return new CashoutResponse(roundId, request.betId(), serverMultiplier, cashoutAmount);
    }

    @Transactional
    public void completeRound(Long roundId, BigDecimal crashPoint) {
        Long crashRoundPk = jdbcTemplate.queryForObject(
                "SELECT TOP 1 id FROM [CasinoSimPlatform_History].[game].[crash_rounds] WHERE round_id=?",
                Long.class,
                roundId
        );

        if (crashRoundPk == null) {
            return;
        }

        jdbcTemplate.update(
                "UPDATE [CasinoSimPlatform_History].[game].[crash_rounds] " +
                        "SET crashed_at=?, is_completed=1 WHERE id=?",
                LocalDateTime.now(),
                crashRoundPk
        );

        jdbcTemplate.update(
                "INSERT INTO [CasinoSimPlatform_History].[game].[crash_history] " +
                        "(round_id, crash_point, crashed_at, created_at) VALUES (?, ?, ?, ?)",
                roundId,
                crashPoint,
                LocalDateTime.now(),
                LocalDateTime.now()
        );

        List<Long> betIds = jdbcTemplate.queryForList(
                "SELECT id FROM [CasinoSimPlatform_History].[game].[bets] WHERE round_id=?",
                Long.class,
                roundId
        );

        for (Long betId : betIds) {
            Integer hasCashout = jdbcTemplate.queryForObject(
                    "SELECT COUNT(1) FROM [CasinoSimPlatform_History].[game].[crash_cashouts] WHERE bet_id=?",
                    Integer.class,
                    betId
            );

            if (hasCashout == null || hasCashout == 0) {
                jdbcTemplate.update(
                        "UPDATE [CasinoSimPlatform_History].[game].[bet_items] " +
                                "SET payout=0, result_status=N'LOSE' WHERE bet_id=?",
                        betId
                );

                jdbcTemplate.update(
                        "UPDATE [CasinoSimPlatform_History].[game].[bets] " +
                                "SET status=N'SETTLED', settled_at=SYSUTCDATETIME() WHERE id=?",
                        betId
                );
            }
        }

        jdbcTemplate.update(
                "UPDATE [CasinoSimPlatform_History].[game].[game_rounds] " +
                        "SET status=N'SETTLED', settled_at=SYSUTCDATETIME(), outcome_json=? WHERE id=?",
                buildOutcomeJson(crashPoint, roundId),
                roundId
        );
    }

    public List<Map<String, Object>> getRecentHistory() {
        return jdbcTemplate.queryForList(
                "SELECT TOP 20 round_id, crash_point, crashed_at " +
                        "FROM [CasinoSimPlatform_History].[game].[crash_history] " +
                        "ORDER BY crashed_at DESC"
        );
    }

    private String buildOutcomeJson(BigDecimal crashPoint, Long roundId) {
        String cp = crashPoint == null ? "0" : crashPoint.toPlainString();
        return "{\"game\":\"CRASH\",\"roundId\":" + roundId + ",\"crashPoint\":" + cp + "}";
    }
}
