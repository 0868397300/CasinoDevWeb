package sopvn.demo.mobile.game.quyetchien;

import jakarta.servlet.ServletContext;
import jakarta.servlet.http.HttpSession;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import sopvn.demo.auth.session.AuthSession;
import sopvn.demo.core.service.WalletService;
import sopvn.demo.game.dto.qc.QcSpinRequest;
import sopvn.demo.game.dto.qc.QcSpinResponse;
import sopvn.demo.game.service.QuyetChienRngService;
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
@RequestMapping("/api/mobile/games/quyet-chien")
public class MobileQuyetChienApiController {

    private static final String GAME_CODE = "QC_01";
    private static final String SKEY_FS_REMAIN = "QC_FS_REMAIN";
    private static final String SKEY_FS_BET = "QC_FS_BET";

    private final QuyetChienRngService quyetChienRngService;
    private final MobileAuthService mobileAuthService;
    private final WalletService walletService;
    private final Map<Long, MobileQuyetChienSession> sessions = new ConcurrentHashMap<>();

    public MobileQuyetChienApiController(
            QuyetChienRngService quyetChienRngService,
            MobileAuthService mobileAuthService,
            WalletService walletService
    ) {
        this.quyetChienRngService = quyetChienRngService;
        this.mobileAuthService = mobileAuthService;
        this.walletService = walletService;
    }

    @GetMapping("/state")
    public ResponseEntity<Map<String, Object>> state(
            @RequestHeader(value = "Authorization", required = false) String authorization
    ) {
        MobileAuthService.AccessClaims claims = validateAccessToken(authorization);
        MobileQuyetChienSession session = sessionFor(claims.userId(), claims.roleCode());

        Map<String, Object> raw = quyetChienRngService.state(session);
        Map<String, Object> out = new LinkedHashMap<>(raw);

        long walletId = walletService.ensureWallet(claims.userId());
        long balance = walletService.getAvailableBalance(walletId);
        long minBet = readLongFromRule(raw, "minBet", 1L);
        long maxBet = readLongFromRule(raw, "maxBet", 40_000L);
        long buyFeatureCostX = readLongFromRule(raw, "buyFeatureCostX", 50L);

        out.put("gameCode", GAME_CODE);
        out.put("balance", balance);
        out.put("availableBalance", balance);
        out.put("minBet", minBet);
        out.put("maxBet", maxBet);
        out.put("buyFeatureCostX", buyFeatureCostX);
        out.put("chipOptions", chipOptions(minBet, maxBet));
        out.put("lockedBet", readLongSession(session, SKEY_FS_BET, 0L));
        return ResponseEntity.ok(out);
    }

    @PostMapping("/spin")
    public ResponseEntity<Map<String, Object>> spin(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody(required = false) QcSpinRequest request
    ) {
        MobileAuthService.AccessClaims claims = validateAccessToken(authorization);
        MobileQuyetChienSession session = sessionFor(claims.userId(), claims.roleCode());

        int freeSpinsBefore = readIntSession(session, SKEY_FS_REMAIN, 0);
        boolean wasInFreeSpins = freeSpinsBefore > 0;
        boolean requestedBuyFeature = request != null && request.buyFeature();

        QcSpinRequest safeRequest = request == null ? new QcSpinRequest(0L, false) : request;
        QcSpinResponse response = quyetChienRngService.spin(safeRequest, session);

        int freeSpinsAfter = Math.max(0, response.freeSpinsRemaining());
        int freeSpinsAwarded;
        if (wasInFreeSpins) {
            int expectedAfterNormalFreeSpin = Math.max(0, freeSpinsBefore - 1);
            freeSpinsAwarded = Math.max(0, freeSpinsAfter - expectedAfterNormalFreeSpin);
        } else {
            freeSpinsAwarded = Math.max(0, freeSpinsAfter);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("gameCode", response.gameCode());
        out.put("betUsed", response.betUsed());
        out.put("inFreeSpins", response.inFreeSpins());
        out.put("wasInFreeSpins", wasInFreeSpins);
        out.put("freeSpinsBefore", freeSpinsBefore);
        out.put("freeSpinsRemaining", response.freeSpinsRemaining());
        out.put("freeSpinsAwarded", freeSpinsAwarded);
        out.put("freeSpinsTriggered", !wasInFreeSpins && freeSpinsAwarded > 0);
        out.put("freeSpinsRetriggered", wasInFreeSpins && freeSpinsAwarded > 0);
        out.put("buyFeature", requestedBuyFeature && !wasInFreeSpins);
        out.put("lockedBet", response.lockedBet());
        out.put("multiplier", response.multiplier());
        out.put("totalWinThisSpin", response.totalWinThisSpin());
        out.put("balanceAfter", response.balanceAfter());
        out.put("rows", response.rows());
        out.put("cols", response.cols());
        out.put("colHeights", response.colHeights());
        out.put("grid", response.grid());
        out.put("cascades", response.cascades());
        out.put("jackpotPool", response.jackpotPool());
        out.put("jackpotHit", response.jackpotHit());
        out.put("jackpotWin", response.jackpotWin());
        out.put("ruleConfig", response.ruleConfig());
        return ResponseEntity.ok(out);
    }

    private MobileAuthService.AccessClaims validateAccessToken(String authorization) {
        return mobileAuthService.validateAccessToken(authorization);
    }

    private MobileQuyetChienSession sessionFor(long userId, String roleCode) {
        MobileQuyetChienSession session = sessions.computeIfAbsent(
                userId,
                key -> new MobileQuyetChienSession()
        );
        AuthSession.setUserId(session, userId);
        AuthSession.setRoleCode(session, roleCode == null || roleCode.isBlank() ? "PLAYER" : roleCode);
        return session;
    }

    private static int readIntSession(HttpSession session, String key, int fallback) {
        Object value = session.getAttribute(key);
        return value instanceof Number number ? number.intValue() : fallback;
    }

    private static long readLongSession(HttpSession session, String key, long fallback) {
        Object value = session.getAttribute(key);
        return value instanceof Number number ? number.longValue() : fallback;
    }

    private long readLongFromRule(Map<String, Object> state, String key, long fallback) {
        Object payloadObject = state.get("ruleConfig");
        if (payloadObject instanceof Map<?, ?> payload) {
            Object directRule = payload.get("rule");
            Long directValue = readLongFromMap(directRule, key);
            if (directValue != null) {
                return directValue;
            }

            Object rulesetObject = payload.get("ruleset");
            if (rulesetObject instanceof Map<?, ?> ruleset) {
                Long nestedValue = readLongFromMap(ruleset.get("config"), key);
                if (nestedValue != null) {
                    return nestedValue;
                }
            }
        }
        return fallback;
    }

    private Long readLongFromMap(Object object, String key) {
        if (object instanceof Map<?, ?> map) {
            Object value = map.get(key);
            if (value instanceof Number number) {
                return number.longValue();
            }
            if (value != null) {
                try {
                    return Long.parseLong(String.valueOf(value).trim());
                } catch (Exception ignored) {
                    return null;
                }
            }
        }
        return null;
    }

    private long[] chipOptions(long minBet, long maxBet) {
        long[] baseOptions = new long[]{1L, 5L, 10L, 20L, 50L, 100L, 200L, 500L, 1_000L, 2_000L, 5_000L, 10_000L, 20_000L, 40_000L};
        List<Long> options = new ArrayList<>();
        for (long chip : baseOptions) {
            if (chip >= minBet && chip <= maxBet) {
                options.add(chip);
            }
        }
        if (options.isEmpty()) {
            options.add(minBet);
        }
        return options.stream().mapToLong(Long::longValue).toArray();
    }

    @ExceptionHandler(MobileAuthException.class)
    public ResponseEntity<Map<String, Object>> handleAuthException(MobileAuthException ex) {
        return ResponseEntity.status(HttpStatus.valueOf(ex.getStatusCode())).body(Map.of(
                "status", ex.getStatusCode(),
                "message", ex.getMessage()
        ));
    }

    @ExceptionHandler(InsufficientChipsException.class)
    public ResponseEntity<Map<String, Object>> handleInsufficientChips(InsufficientChipsException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                "status", 409,
                "message", ex.getMessage()
        ));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleBadRequest(IllegalArgumentException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of(
                "status", 400,
                "message", ex.getMessage()
        ));
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, Object>> handleConflict(IllegalStateException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                "status", 409,
                "message", ex.getMessage()
        ));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleUnexpected(Exception ex) {
        ex.printStackTrace();
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of(
                "status", 500,
                "message", "Không thể xử lý Quyết Chiến mobile."
        ));
    }

    private static final class MobileQuyetChienSession implements HttpSession {
        private final String id = "mobile-qc-" + UUID.randomUUID();
        private final long createdAt = System.currentTimeMillis();
        private int maxInactiveInterval = 1800;
        private final Map<String, Object> attributes = new ConcurrentHashMap<>();

        @Override public long getCreationTime() { return createdAt; }
        @Override public String getId() { return id; }
        @Override public long getLastAccessedTime() { return System.currentTimeMillis(); }
        @Override public ServletContext getServletContext() { return null; }
        @Override public void setMaxInactiveInterval(int interval) { this.maxInactiveInterval = interval; }
        @Override public int getMaxInactiveInterval() { return maxInactiveInterval; }
        @Override public Object getAttribute(String name) { return attributes.get(name); }
        @Override public Enumeration<String> getAttributeNames() { return Collections.enumeration(attributes.keySet()); }
        @Override public void setAttribute(String name, Object value) {
            if (value == null) {
                attributes.remove(name);
            } else {
                attributes.put(name, value);
            }
        }
        @Override public void removeAttribute(String name) { attributes.remove(name); }
        @Override public void invalidate() { attributes.clear(); }
        @Override public boolean isNew() { return false; }
    }
}
