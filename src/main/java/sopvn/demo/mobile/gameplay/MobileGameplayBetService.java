package sopvn.demo.mobile.gameplay;

import jakarta.persistence.EntityManager;
import jakarta.persistence.NoResultException;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sopvn.demo.mobile.auth.MobileAuthException;
import sopvn.demo.mobile.auth.MobileAuthService;
import sopvn.demo.mobile.gameplay.dto.MobileBetPlaceRequest;
import sopvn.demo.mobile.gameplay.dto.MobileBetPlaceResponse;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

@Service
public class MobileGameplayBetService {

    private final MobileAuthService mobileAuthService;

    @PersistenceContext(unitName = "core")
    private EntityManager coreEm;

    @PersistenceContext(unitName = "history")
    private EntityManager historyEm;

    public MobileGameplayBetService(MobileAuthService mobileAuthService) {
        this.mobileAuthService = mobileAuthService;
    }

    @Transactional(transactionManager = "historyTransactionManager")
    public MobileBetPlaceResponse placeBet(
            String authorization,
            MobileBetPlaceRequest request
    ) {
        if (request == null) {
            throw new MobileGameplayException(422, "Betting data is missing.");
        }

        MobileAuthService.AccessClaims claims = validateAccessToken(authorization);
        long userId = claims.userId();

        Long sessionId = request.sessionId();
        Long amount = request.amount();
        String clientRequestId = request.normalizedClientRequestId();

        if (sessionId == null || sessionId <= 0) {
            throw new MobileGameplayException(422, "The sessionId is missing.");
        }

        if (amount == null || amount <= 0) {
            throw new MobileGameplayException(422, "The bet amount must be greater than 0.");
        }

        if (clientRequestId == null || clientRequestId.isBlank()) {
            clientRequestId = "mobile-" + UUID.randomUUID();
        }

        if (clientRequestId.length() > 80) {
            clientRequestId = clientRequestId.substring(0, 80);
        }

        SessionRow session = findStartedSession(sessionId, userId);
        if (session == null) {
            throw new MobileGameplayException(404, "No active game session was found.");
        }

        if (!"STARTED".equalsIgnoreCase(nullToEmpty(session.status()))) {
            throw new MobileGameplayException(409, "The game session is no longer in the STARTED state.");
        }

        GameRow game = findGame(session.gameId());
        if (game == null) {
            throw new MobileGameplayException(404, "The game associated with this session was not found.");
        }

        if (!"ACTIVE".equalsIgnoreCase(nullToEmpty(game.status()))) {
            throw new MobileGameplayException(403, "The game is currently inactive.");
        }

        RoomRow room = null;
        if (request.roomId() != null && request.roomId() > 0) {
            room = findRoom(game.id(), request.roomId());
            if (room == null) {
                throw new MobileGameplayException(404, "The game room was not found.");
            }
            if (!"ACTIVE".equalsIgnoreCase(nullToEmpty(room.status()))) {
                throw new MobileGameplayException(403, "The room is under maintenance or inactive.");
            }
        }

        long minBet = room == null ? game.minBet() : room.minBet();
        long maxBet = room == null ? game.maxBet() : room.maxBet();

        if (amount < minBet) {
            throw new MobileGameplayException(
                    422,
                    "The bet amount is below the minimum limit of " + minBet + "."
            );
        }

        if (amount > maxBet) {
            throw new MobileGameplayException(
                    422,
                    "The bet amount exceeds the maximum limit of " + maxBet + "."
            );
        }

        WalletRow wallet = null;
        if ("CHIP".equalsIgnoreCase(session.mode())) {
            wallet = findWallet(userId);
            if (wallet == null) {
                throw new MobileGameplayException(409, "The account does not have a CHIP wallet.");
            }
            if (wallet.availableBalance() < amount) {
                throw new MobileGameplayException(409, "The available balance is insufficient to place this bet.");
            }
        }

        ExistingBetRow existingBet = findExistingBet(userId, clientRequestId);
        if (existingBet != null) {
            return toResponse(
                    existingBet.betId(),
                    existingBet.roundId(),
                    session,
                    game.id(),
                    room == null ? existingBet.roomId() : room.id(),
                    userId,
                    existingBet.amount(),
                    existingBet.status(),
                    clientRequestId,
                    existingBet.placedAt(),
                    wallet,
                    true
            );
        }

        Long roundId = createRound(game.id(), room == null ? null : room.id());
        Long betId = createBet(roundId, userId, amount, clientRequestId);
        createBetItem(
                betId,
                request.normalizedBetTypeCode(),
                request.normalizedSelectionCode(),
                amount,
                request.normalizedOdds()
        );

        PlacedBetRow placedBet = findBetById(betId);

        return toResponse(
                placedBet.betId(),
                placedBet.roundId(),
                session,
                game.id(),
                room == null ? null : room.id(),
                userId,
                placedBet.amount(),
                placedBet.status(),
                clientRequestId,
                placedBet.placedAt(),
                wallet,
                false
        );
    }

    private MobileAuthService.AccessClaims validateAccessToken(String authorization) {
        try {
            return mobileAuthService.validateAccessToken(authorization);
        } catch (MobileAuthException ex) {
            throw new MobileGameplayException(ex.getStatusCode(), ex.getMessage());
        }
    }

    private SessionRow findStartedSession(long sessionId, long userId) {
        try {
            Object[] row = (Object[]) historyEm.createNativeQuery("""
                    SELECT TOP (1)
                           id, user_id, game_id, mode, status, started_at
                    FROM game.game_sessions
                    WHERE id = ?
                      AND user_id = ?
                    """)
                    .setParameter(1, sessionId)
                    .setParameter(2, userId)
                    .getSingleResult();

            return new SessionRow(
                    toLong(row[0]),
                    toLong(row[1]),
                    toLong(row[2]),
                    toStringValue(row[3]),
                    toStringValue(row[4]),
                    toLocalDateTime(row[5])
            );
        } catch (NoResultException ex) {
            return null;
        }
    }

    private GameRow findGame(long gameId) {
        try {
            Object[] row = (Object[]) coreEm.createNativeQuery("""
                    SELECT TOP (1)
                           id, code, name, status, min_bet, max_bet
                    FROM game.games
                    WHERE id = ?
                    """)
                    .setParameter(1, gameId)
                    .getSingleResult();

            return new GameRow(
                    toLong(row[0]),
                    toStringValue(row[1]),
                    toStringValue(row[2]),
                    toStringValue(row[3]),
                    toLong(row[4]),
                    toLong(row[5])
            );
        } catch (NoResultException ex) {
            return null;
        }
    }

    private RoomRow findRoom(long gameId, long roomId) {
        try {
            Object[] row = (Object[]) coreEm.createNativeQuery("""
                    SELECT TOP (1)
                           id, room_code, name, status, min_bet, max_bet
                    FROM game.game_rooms
                    WHERE id = ?
                      AND game_id = ?
                    """)
                    .setParameter(1, roomId)
                    .setParameter(2, gameId)
                    .getSingleResult();

            return new RoomRow(
                    toLong(row[0]),
                    toStringValue(row[1]),
                    toStringValue(row[2]),
                    toStringValue(row[3]),
                    toLong(row[4]),
                    toLong(row[5])
            );
        } catch (NoResultException ex) {
            return null;
        }
    }

    private WalletRow findWallet(long userId) {
        try {
            Object[] row = (Object[]) coreEm.createNativeQuery("""
                    SELECT TOP (1)
                           id, currency_code, available_balance, held_balance
                    FROM wallet.wallets
                    WHERE user_id = ?
                      AND currency_code = N'CHIP'
                    ORDER BY id ASC
                    """)
                    .setParameter(1, userId)
                    .getSingleResult();

            return new WalletRow(
                    toLong(row[0]),
                    toStringValue(row[1]),
                    toLong(row[2]),
                    toLong(row[3])
            );
        } catch (NoResultException ex) {
            return null;
        }
    }

    private ExistingBetRow findExistingBet(long userId, String clientRequestId) {
        try {
            Object[] row = (Object[]) historyEm.createNativeQuery("""
                    SELECT TOP (1)
                           b.id,
                           b.round_id,
                           gr.room_id,
                           b.total_stake,
                           b.status,
                           b.placed_at
                    FROM game.bets b
                    JOIN game.game_rounds gr ON gr.id = b.round_id
                    WHERE b.user_id = ?
                      AND b.client_request_id = ?
                    ORDER BY b.id DESC
                    """)
                    .setParameter(1, userId)
                    .setParameter(2, clientRequestId)
                    .getSingleResult();

            return new ExistingBetRow(
                    toLong(row[0]),
                    toLong(row[1]),
                    toLong(row[2]),
                    toLong(row[3]),
                    toStringValue(row[4]),
                    toLocalDateTime(row[5])
            );
        } catch (NoResultException ex) {
            return null;
        }
    }

    private Long createRound(long gameId, Long roomId) {
        long roundNo = nextRoundNo(gameId);

        Object value = historyEm.createNativeQuery("""
                INSERT INTO game.game_rounds(game_id, room_id, round_no, status, opened_at)
                OUTPUT INSERTED.id
                VALUES (?, ?, ?, N'BETTING', SYSUTCDATETIME())
                """)
                .setParameter(1, gameId)
                .setParameter(2, roomId)
                .setParameter(3, roundNo)
                .getSingleResult();

        return toLong(value);
    }

    private long nextRoundNo(long gameId) {
        Object value = historyEm.createNativeQuery("""
                SELECT ISNULL(MAX(round_no), 0) + 1
                FROM game.game_rounds
                WHERE game_id = ?
                """)
                .setParameter(1, gameId)
                .getSingleResult();

        Long result = toLong(value);
        return result == null ? 1L : result;
    }

    private Long createBet(
            long roundId,
            long userId,
            long amount,
            String clientRequestId
    ) {
        Object value = historyEm.createNativeQuery("""
                INSERT INTO game.bets(round_id, user_id, total_stake, status, placed_at, client_request_id)
                OUTPUT INSERTED.id
                VALUES (?, ?, ?, N'PLACED', SYSUTCDATETIME(), ?)
                """)
                .setParameter(1, roundId)
                .setParameter(2, userId)
                .setParameter(3, amount)
                .setParameter(4, clientRequestId)
                .getSingleResult();

        return toLong(value);
    }

    private void createBetItem(
            long betId,
            String betTypeCode,
            String selectionCode,
            long amount,
            BigDecimal odds
    ) {
        historyEm.createNativeQuery("""
                INSERT INTO game.bet_items(bet_id, bet_type_code, selection_code, stake, odds, payout, result_status)
                VALUES (?, ?, ?, ?, ?, 0, N'LOSE')
                """)
                .setParameter(1, betId)
                .setParameter(2, betTypeCode)
                .setParameter(3, selectionCode)
                .setParameter(4, amount)
                .setParameter(5, odds)
                .executeUpdate();
    }

    private PlacedBetRow findBetById(long betId) {
        try {
            Object[] row = (Object[]) historyEm.createNativeQuery("""
                    SELECT TOP (1)
                           id, round_id, total_stake, status, placed_at
                    FROM game.bets
                    WHERE id = ?
                    """)
                    .setParameter(1, betId)
                    .getSingleResult();

            return new PlacedBetRow(
                    toLong(row[0]),
                    toLong(row[1]),
                    toLong(row[2]),
                    toStringValue(row[3]),
                    toLocalDateTime(row[4])
            );
        } catch (NoResultException ex) {
            throw new MobileGameplayException(500, "Unable to read the newly created bet.");
        }
    }

    private MobileBetPlaceResponse toResponse(
            Long betId,
            Long roundId,
            SessionRow session,
            Long gameId,
            Long roomId,
            Long userId,
            Long amount,
            String status,
            String clientRequestId,
            LocalDateTime placedAt,
            WalletRow wallet,
            boolean duplicateRequest
    ) {
        return new MobileBetPlaceResponse(
                betId,
                roundId,
                session.id(),
                gameId,
                roomId,
                userId,
                amount,
                status,
                clientRequestId,
                toIso(placedAt),
                wallet == null ? null : new MobileBetPlaceResponse.WalletSnapshot(
                        wallet.id(),
                        wallet.currencyCode(),
                        wallet.availableBalance(),
                        wallet.heldBalance()
                ),
                duplicateRequest
        );
    }

    private Long toLong(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        return Long.parseLong(value.toString());
    }

    private String toStringValue(Object value) {
        return value == null ? null : value.toString();
    }

    private LocalDateTime toLocalDateTime(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof LocalDateTime localDateTime) {
            return localDateTime;
        }
        if (value instanceof java.sql.Timestamp timestamp) {
            return timestamp.toLocalDateTime();
        }
        return LocalDateTime.parse(value.toString());
    }

    private String toIso(LocalDateTime value) {
        if (value == null) {
            return null;
        }
        return OffsetDateTime.of(value, ZoneOffset.UTC).toString();
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private record SessionRow(
            Long id,
            Long userId,
            Long gameId,
            String mode,
            String status,
            LocalDateTime startedAt
    ) {}

    private record GameRow(
            Long id,
            String code,
            String name,
            String status,
            Long minBet,
            Long maxBet
    ) {}

    private record RoomRow(
            Long id,
            String code,
            String name,
            String status,
            Long minBet,
            Long maxBet
    ) {}

    private record WalletRow(
            Long id,
            String currencyCode,
            Long availableBalance,
            Long heldBalance
    ) {}

    private record ExistingBetRow(
            Long betId,
            Long roundId,
            Long roomId,
            Long amount,
            String status,
            LocalDateTime placedAt
    ) {}

    private record PlacedBetRow(
            Long betId,
            Long roundId,
            Long amount,
            String status,
            LocalDateTime placedAt
    ) {}
}