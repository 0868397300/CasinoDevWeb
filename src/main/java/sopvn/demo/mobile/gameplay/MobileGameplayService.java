package sopvn.demo.mobile.gameplay;

import jakarta.persistence.EntityManager;
import jakarta.persistence.NoResultException;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sopvn.demo.game.dto.GameRuleOddsConfig;
import sopvn.demo.game.repository.GameRuleConfigRepository;
import sopvn.demo.mobile.auth.MobileAuthException;
import sopvn.demo.mobile.auth.MobileAuthService;
import sopvn.demo.mobile.gameplay.dto.MobileGameSessionInitRequest;
import sopvn.demo.mobile.gameplay.dto.MobileGameSessionInitResponse;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@Service
public class MobileGameplayService {

    private final MobileAuthService mobileAuthService;
    private final GameRuleConfigRepository gameRuleConfigRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @PersistenceContext(unitName = "core")
    private EntityManager coreEm;

    @PersistenceContext(unitName = "history")
    private EntityManager historyEm;

    public MobileGameplayService(
            MobileAuthService mobileAuthService,
            GameRuleConfigRepository gameRuleConfigRepository
    ) {
        this.mobileAuthService = mobileAuthService;
        this.gameRuleConfigRepository = gameRuleConfigRepository;
    }

    @Transactional(transactionManager = "historyTransactionManager")
    public MobileGameSessionInitResponse initSession(
            String authorization,
            MobileGameSessionInitRequest request
    ) {
        if (request == null) {
            throw new MobileGameplayException(422, "Game session initialization data is missing.");
        }

        MobileAuthService.AccessClaims claims = validateAccessToken(authorization);
        long userId = claims.userId();

        String mode = request.normalizedMode();
        if (!"CHIP".equals(mode) && !"DEMO".equals(mode)) {
            throw new MobileGameplayException(422, "The game mode is invalid.");
        }

        GameRow game = findGame(request.gameId(), request.normalizedGameCode());
        if (game == null) {
            throw new MobileGameplayException(404, "The game was not found.");
        }

        if (!"ACTIVE".equalsIgnoreCase(nullToEmpty(game.status()))) {
            throw new MobileGameplayException(403, "The game is currently inactive.");
        }

        if ("DEMO".equals(mode) && !game.hasDemo()) {
            throw new MobileGameplayException(403, "This game does not currently support demo mode.");
        }

        RoomRow room = findRoom(game.id(), request.roomId(), request.normalizedRoomCode());
        if (room != null && !"ACTIVE".equalsIgnoreCase(nullToEmpty(room.status()))) {
            throw new MobileGameplayException(403, "The room is under maintenance or inactive.");
        }

        WalletRow wallet = findWallet(userId);
        if (wallet == null && "CHIP".equals(mode)) {
            throw new MobileGameplayException(409, "The account does not have a CHIP wallet.");
        }

        SessionRow session = findStartedSession(userId, game.id(), mode);
        boolean restored = true;

        if (session == null) {
            Long sessionId = insertSession(userId, game.id(), mode);
            session = findSessionById(sessionId);
            restored = false;
        }

        Long effectiveMinBet = room == null ? game.minBet() : room.minBet();
        Long effectiveMaxBet = room == null ? game.maxBet() : room.maxBet();

        GameRuleOddsConfig ruleConfig = gameRuleConfigRepository.findForRoom(
                game.code(),
                room == null ? null : room.code()
        );

        Map<String, Object> rules = parseJsonMap(ruleConfig == null ? null : ruleConfig.ruleConfigJson());
        Map<String, Object> odds = parseJsonMap(ruleConfig == null ? null : ruleConfig.oddsParamsJson());
        List<MobileGameSessionInitResponse.RecentResultInfo> recentResults = findRecentResults(game.id());

        return new MobileGameSessionInitResponse(
                new MobileGameSessionInitResponse.SessionInfo(
                        session.id(),
                        session.mode(),
                        session.status(),
                        toIso(session.startedAt()),
                        restored
                ),
                new MobileGameSessionInitResponse.GameInfo(
                        game.id(),
                        game.code(),
                        game.name(),
                        game.status(),
                        game.minBet(),
                        game.maxBet(),
                        game.hasDemo()
                ),
                room == null ? null : new MobileGameSessionInitResponse.RoomInfo(
                        room.id(),
                        room.code(),
                        room.name(),
                        room.status(),
                        room.minBet(),
                        room.maxBet(),
                        room.maxPlayers(),
                        countRoomPlayers(room.id())
                ),
                wallet == null ? null : new MobileGameSessionInitResponse.WalletInfo(
                        wallet.id(),
                        wallet.currencyCode(),
                        wallet.availableBalance(),
                        wallet.heldBalance(),
                        "DEMO".equals(mode) || wallet.availableBalance() >= effectiveMinBet
                ),
                new MobileGameSessionInitResponse.BetLimitInfo(
                        effectiveMinBet,
                        effectiveMaxBet
                ),
                rules,
                odds,
                recentResults
        );
    }

    private MobileAuthService.AccessClaims validateAccessToken(String authorization) {
        try {
            return mobileAuthService.validateAccessToken(authorization);
        } catch (MobileAuthException ex) {
            throw new MobileGameplayException(ex.getStatusCode(), ex.getMessage());
        }
    }

    private GameRow findGame(Long gameId, String gameCode) {
        try {
            String sql;
            Object parameter;

            if (gameId != null && gameId > 0) {
                sql = """
                        SELECT TOP (1)
                               id, code, name, status, min_bet, max_bet, has_demo
                        FROM game.games
                        WHERE id = ?
                        """;
                parameter = gameId;
            } else if (gameCode != null && !gameCode.isBlank()) {
                sql = """
                        SELECT TOP (1)
                               id, code, name, status, min_bet, max_bet, has_demo
                        FROM game.games
                        WHERE code = ?
                        """;
                parameter = gameCode;
            } else {
                throw new MobileGameplayException(422, "The gameId or gameCode is missing.");
            }

            Object[] row = (Object[]) coreEm.createNativeQuery(sql)
                    .setParameter(1, parameter)
                    .getSingleResult();

            return new GameRow(
                    toLong(row[0]),
                    toStringValue(row[1]),
                    toStringValue(row[2]),
                    toStringValue(row[3]),
                    toLong(row[4]),
                    toLong(row[5]),
                    toBoolean(row[6])
            );
        } catch (NoResultException ex) {
            return null;
        }
    }

    private RoomRow findRoom(Long gameId, Long roomId, String roomCode) {
        try {
            if (roomId == null && (roomCode == null || roomCode.isBlank())) {
                return null;
            }

            String sql;
            Object parameter;

            if (roomId != null && roomId > 0) {
                sql = """
                        SELECT TOP (1)
                               id, room_code, name, status, min_bet, max_bet, max_players
                        FROM game.game_rooms
                        WHERE game_id = ? AND id = ?
                        """;
                Object[] row = (Object[]) coreEm.createNativeQuery(sql)
                        .setParameter(1, gameId)
                        .setParameter(2, roomId)
                        .getSingleResult();

                return mapRoom(row);
            }

            sql = """
                    SELECT TOP (1)
                           id, room_code, name, status, min_bet, max_bet, max_players
                    FROM game.game_rooms
                    WHERE game_id = ? AND room_code = ?
                    """;
            parameter = roomCode;

            Object[] row = (Object[]) coreEm.createNativeQuery(sql)
                    .setParameter(1, gameId)
                    .setParameter(2, parameter)
                    .getSingleResult();

            return mapRoom(row);
        } catch (NoResultException ex) {
            throw new MobileGameplayException(404, "The game room was not found.");
        }
    }

    private RoomRow mapRoom(Object[] row) {
        return new RoomRow(
                toLong(row[0]),
                toStringValue(row[1]),
                toStringValue(row[2]),
                toStringValue(row[3]),
                toLong(row[4]),
                toLong(row[5]),
                toInt(row[6])
        );
    }

    private WalletRow findWallet(long userId) {
        try {
            Object[] row = (Object[]) coreEm.createNativeQuery("""
                    SELECT TOP (1)
                           id, currency_code, available_balance, held_balance
                    FROM wallet.wallets
                    WHERE user_id = ?
                    ORDER BY CASE WHEN currency_code = N'CHIP' THEN 0 ELSE 1 END, id ASC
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

    private SessionRow findStartedSession(long userId, long gameId, String mode) {
        try {
            Object[] row = (Object[]) historyEm.createNativeQuery("""
                    SELECT TOP (1)
                           id, mode, status, started_at
                    FROM game.game_sessions
                    WHERE user_id = ?
                      AND game_id = ?
                      AND mode = ?
                      AND status = N'STARTED'
                    ORDER BY id DESC
                    """)
                    .setParameter(1, userId)
                    .setParameter(2, gameId)
                    .setParameter(3, mode)
                    .getSingleResult();

            return new SessionRow(
                    toLong(row[0]),
                    toStringValue(row[1]),
                    toStringValue(row[2]),
                    toLocalDateTime(row[3])
            );
        } catch (NoResultException ex) {
            return null;
        }
    }

    private SessionRow findSessionById(Long sessionId) {
        try {
            Object[] row = (Object[]) historyEm.createNativeQuery("""
                    SELECT TOP (1)
                           id, mode, status, started_at
                    FROM game.game_sessions
                    WHERE id = ?
                    """)
                    .setParameter(1, sessionId)
                    .getSingleResult();

            return new SessionRow(
                    toLong(row[0]),
                    toStringValue(row[1]),
                    toStringValue(row[2]),
                    toLocalDateTime(row[3])
            );
        } catch (NoResultException ex) {
            throw new MobileGameplayException(500, "Unable to read the newly created game session.");
        }
    }

    private Long insertSession(long userId, long gameId, String mode) {
        Object value = historyEm.createNativeQuery("""
                INSERT INTO game.game_sessions(user_id, game_id, mode, status, started_at)
                OUTPUT INSERTED.id
                VALUES (?, ?, ?, N'STARTED', SYSUTCDATETIME())
                """)
                .setParameter(1, userId)
                .setParameter(2, gameId)
                .setParameter(3, mode)
                .getSingleResult();

        return toLong(value);
    }

    private Integer countRoomPlayers(Long roomId) {
        if (roomId == null) {
            return 0;
        }

        Object value = coreEm.createNativeQuery("""
                SELECT COUNT(1)
                FROM game.room_members
                WHERE room_id = ?
                  AND left_at IS NULL
                """)
                .setParameter(1, roomId)
                .getSingleResult();

        return toInt(value);
    }

    private List<MobileGameSessionInitResponse.RecentResultInfo> findRecentResults(long gameId) {
        List<?> rows = historyEm.createNativeQuery("""
                SELECT TOP (8)
                       gr.id AS round_id,
                       gr.outcome_json,
                       res.result_hash,
                       COALESCE(res.created_at, gr.settled_at, gr.opened_at) AS created_at
                FROM game.game_rounds gr
                LEFT JOIN game.game_results res ON res.round_id = gr.id
                WHERE gr.game_id = ?
                  AND gr.status = N'SETTLED'
                ORDER BY COALESCE(res.created_at, gr.settled_at, gr.opened_at) DESC, gr.id DESC
                """)
                .setParameter(1, gameId)
                .getResultList();

        List<MobileGameSessionInitResponse.RecentResultInfo> results = new ArrayList<>();
        for (Object item : rows) {
            Object[] row = (Object[]) item;
            results.add(new MobileGameSessionInitResponse.RecentResultInfo(
                    toLong(row[0]),
                    row[1] == null ? null : row[1].toString(),
                    row[2] == null ? null : row[2].toString(),
                    toIso(toLocalDateTime(row[3]))
            ));
        }
        return results;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> parseJsonMap(String json) {
        if (json == null || json.isBlank()) {
            return Collections.emptyMap();
        }

        try {
            Object parsed = objectMapper.readValue(json, Map.class);
            if (parsed instanceof Map<?, ?> map) {
                return (Map<String, Object>) map;
            }
        } catch (Exception ignored) {
            return Collections.emptyMap();
        }

        return Collections.emptyMap();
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

    private Integer toInt(Object value) {
        if (value == null) {
            return 0;
        }
        if (value instanceof Number number) {
            return number.intValue();
        }
        return Integer.parseInt(value.toString());
    }

    private boolean toBoolean(Object value) {
        if (value == null) {
            return false;
        }
        if (value instanceof Boolean bool) {
            return bool;
        }
        if (value instanceof Number number) {
            return number.intValue() != 0;
        }
        String text = value.toString().trim();
        return "true".equalsIgnoreCase(text) || "1".equals(text);
    }

    private String toStringValue(Object value) {
        return value == null ? null : value.toString();
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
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

    private record GameRow(
            Long id,
            String code,
            String name,
            String status,
            Long minBet,
            Long maxBet,
            boolean hasDemo
    ) {}

    private record RoomRow(
            Long id,
            String code,
            String name,
            String status,
            Long minBet,
            Long maxBet,
            Integer maxPlayers
    ) {}

    private record WalletRow(
            Long id,
            String currencyCode,
            Long availableBalance,
            Long heldBalance
    ) {}

    private record SessionRow(
            Long id,
            String mode,
            String status,
            LocalDateTime startedAt
    ) {}
}