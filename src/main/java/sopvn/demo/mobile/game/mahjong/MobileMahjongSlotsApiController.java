package sopvn.demo.mobile.game.mahjong;

import jakarta.servlet.ServletContext;
import jakarta.servlet.http.HttpSession;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import sopvn.demo.auth.session.AuthSession;
import sopvn.demo.core.service.WalletService;
import sopvn.demo.game.dto.SlotsSpinRequest;
import sopvn.demo.game.dto.SlotsSpinResponse;
import sopvn.demo.game.service.SlotsMahjongService;
import sopvn.demo.mobile.auth.MobileAuthException;
import sopvn.demo.mobile.auth.MobileAuthService;
import sopvn.demo.wallet.exception.InsufficientChipsException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@RestController
@RequestMapping("/api/mobile/games/mahjong-slots")
public class MobileMahjongSlotsApiController {

    private static final String GAME_CODE = "SLOTS_MJ_01";

    private final SlotsMahjongService slotsMahjongService;
    private final MobileAuthService mobileAuthService;
    private final WalletService walletService;
    private final Map<Long, MobileSlotsSession> sessions = new ConcurrentHashMap<>();

    public MobileMahjongSlotsApiController(
            SlotsMahjongService slotsMahjongService,
            MobileAuthService mobileAuthService,
            WalletService walletService
    ) {
        this.slotsMahjongService = slotsMahjongService;
        this.mobileAuthService = mobileAuthService;
        this.walletService = walletService;
    }

    @GetMapping("/state")
    public ResponseEntity<Map<String, Object>> state(
            @RequestHeader(value = "Authorization", required = false) String authorization
    ) {
        MobileAuthService.AccessClaims claims = validateAccessToken(authorization);

        MobileSlotsSession session = sessionFor(
                claims.userId(),
                claims.roleCode()
        );

        Map<String, Object> raw = slotsMahjongService.state(
                GAME_CODE,
                session
        );

        Map<String, Object> out = new LinkedHashMap<>(raw);

        long walletId = walletService.ensureWallet(claims.userId());
        long balance = walletService.getAvailableBalance(walletId);

        long minBet = readLongFromRule(raw, "minBet", 1L);
        long maxBet = readLongFromRule(raw, "maxBet", 40_000L);

        out.put("balance", balance);
        out.put("availableBalance", balance);
        out.put("minBet", minBet);
        out.put("maxBet", maxBet);
        out.put("chipOptions", chipOptions(minBet, maxBet));

        return ResponseEntity.ok(out);
    }

    @PostMapping("/spin")
    public ResponseEntity<SlotsSpinResponse> spin(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody(required = false) SlotsSpinRequest request
    ) {
        MobileAuthService.AccessClaims claims = validateAccessToken(authorization);

        MobileSlotsSession session = sessionFor(
                claims.userId(),
                claims.roleCode()
        );

        long bet = request == null ? 0L : request.bet();
        boolean buyScatter = request != null && request.buyScatter();

        return ResponseEntity.ok(
                slotsMahjongService.spin(
                        GAME_CODE,
                        bet,
                        buyScatter,
                        session
                )
        );
    }

    private MobileAuthService.AccessClaims validateAccessToken(String authorization) {
        return mobileAuthService.validateAccessToken(authorization);
    }

    private MobileSlotsSession sessionFor(long userId, String roleCode) {
        MobileSlotsSession session = sessions.computeIfAbsent(
                userId,
                key -> new MobileSlotsSession()
        );

        AuthSession.setUserId(session, userId);
        AuthSession.setRoleCode(
                session,
                roleCode == null || roleCode.isBlank() ? "PLAYER" : roleCode
        );

        return session;
    }

    private long readLongFromRule(
            Map<String, Object> state,
            String key,
            long fallback
    ) {
        Object payloadObject = state.get("ruleConfig");

        if (payloadObject instanceof Map<?, ?> payload) {
            Object ruleObject = payload.get("rule");

            if (ruleObject instanceof Map<?, ?> rule) {
                Object value = rule.get(key);

                if (value instanceof Number number) {
                    return number.longValue();
                }

                if (value != null) {
                    try {
                        return Long.parseLong(String.valueOf(value).trim());
                    } catch (Exception ignored) {
                        return fallback;
                    }
                }
            }
        }

        return fallback;
    }

    private long[] chipOptions(long minBet, long maxBet) {
        long[] baseOptions = new long[]{
                1L,
                5L,
                10L,
                20L,
                50L,
                100L,
                200L,
                500L,
                1_000L,
                2_000L,
                5_000L,
                10_000L,
                20_000L,
                40_000L
        };

        List<Long> options = new ArrayList<>();

        for (long chip : baseOptions) {
            if (chip >= minBet && chip <= maxBet) {
                options.add(chip);
            }
        }

        if (options.isEmpty()) {
            options.add(minBet);
        }

        return options.stream()
                .mapToLong(Long::longValue)
                .toArray();
    }

    @ExceptionHandler(MobileAuthException.class)
    public ResponseEntity<Map<String, Object>> handleAuthException(
            MobileAuthException ex
    ) {
        return ResponseEntity
                .status(HttpStatus.valueOf(ex.getStatusCode()))
                .body(Map.of(
                        "status", ex.getStatusCode(),
                        "message", ex.getMessage()
                ));
    }

    @ExceptionHandler(InsufficientChipsException.class)
    public ResponseEntity<Map<String, Object>> handleInsufficientChips(
            InsufficientChipsException ex
    ) {
        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(Map.of(
                        "status", 409,
                        "message", ex.getMessage()
                ));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleBadRequest(
            IllegalArgumentException ex
    ) {
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(Map.of(
                        "status", 400,
                        "message", ex.getMessage()
                ));
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, Object>> handleConflict(
            IllegalStateException ex
    ) {
        String code = ex.getMessage() == null ? "CONFLICT" : ex.getMessage();
        String message = switch (code) {
            case "SPIN_IN_PROGRESS" -> "Lượt quay trước vẫn đang được xử lý. Vui lòng chờ kết quả.";
            case "IN_FREE_SPIN" -> "Đang trong vòng Scatter nên không thể mua thêm.";
            default -> code;
        };
        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(Map.of(
                        "status", 409,
                        "code", code,
                        "message", message
                ));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleUnexpected(Exception ex) {
        ex.printStackTrace();

        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of(
                        "status", 500,
                        "message", "Không thể xử lý Mahjong Slots mobile."
                ));
    }

    private static final class MobileSlotsSession implements HttpSession {
        private final String id = "mobile-slots-" + UUID.randomUUID();
        private final long createdAt = System.currentTimeMillis();
        private int maxInactiveInterval = 1800;
        private final Map<String, Object> attributes = new ConcurrentHashMap<>();

        @Override
        public long getCreationTime() {
            return createdAt;
        }

        @Override
        public String getId() {
            return id;
        }

        @Override
        public long getLastAccessedTime() {
            return System.currentTimeMillis();
        }

        @Override
        public ServletContext getServletContext() {
            return null;
        }

        @Override
        public void setMaxInactiveInterval(int interval) {
            this.maxInactiveInterval = interval;
        }

        @Override
        public int getMaxInactiveInterval() {
            return maxInactiveInterval;
        }

        @Override
        public Object getAttribute(String name) {
            return attributes.get(name);
        }

        @Override
        public Enumeration<String> getAttributeNames() {
            return Collections.enumeration(attributes.keySet());
        }

        @Override
        public void setAttribute(String name, Object value) {
            if (value == null) {
                attributes.remove(name);
                return;
            }

            attributes.put(name, value);
        }

        @Override
        public void removeAttribute(String name) {
            attributes.remove(name);
        }

        @Override
        public void invalidate() {
            attributes.clear();
        }

        @Override
        public boolean isNew() {
            return false;
        }
    }
}
