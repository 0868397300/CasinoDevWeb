package sopvn.demo.game.crash.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
public class CrashWebSocketHandler {

    private static final Logger log = LoggerFactory.getLogger(CrashWebSocketHandler.class);
    private static final String ROOM_CODE = CrashRoomLoopService.ROOM_CODE;

    private final SimpMessagingTemplate messagingTemplate;
    private final CrashService crashService;
    private final Map<String, CrashRoundState> roomStates = new ConcurrentHashMap<>();
    private final AtomicBoolean tickRunning = new AtomicBoolean(false);

    public CrashWebSocketHandler(SimpMessagingTemplate messagingTemplate,
                                 @Lazy CrashService crashService) {
        this.messagingTemplate = messagingTemplate;
        this.crashService = crashService;
    }

    public static class CrashRoundState {
        private volatile BigDecimal currentMultiplier = BigDecimal.valueOf(1.00);
        private volatile boolean flying = false;
        private volatile boolean settlementPending = false;
        private volatile long lastAutoCashoutScanNanos = 0L;
        private BigDecimal crashPoint;
        private Long roundId;

        public BigDecimal getCurrentMultiplier() { return currentMultiplier; }
        public boolean isFlying() { return flying; }
        public boolean isSettlementPending() { return settlementPending; }
        public BigDecimal getCrashPoint() { return crashPoint; }
        public Long getRoundId() { return roundId; }
    }

    public void startFlight(String roomCode, Long roundId, BigDecimal crashPoint) {
        CrashRoundState state = new CrashRoundState();
        state.roundId = roundId;
        state.crashPoint = crashPoint == null ? BigDecimal.ONE : crashPoint;
        state.currentMultiplier = BigDecimal.ONE.setScale(2);
        state.flying = true;
        roomStates.put(roomCode, state);

        safeSend(roomCode, Map.of("type", "ROUND_START", "roundId", roundId));
    }

    public CrashRoundState getState(String roomCode) {
        return roomStates.get(roomCode);
    }

    /** Room loop must wait until both flight and DB settlement are finished. */
    public boolean isRoomFlying(String roomCode) {
        CrashRoundState state = roomStates.get(roomCode);
        return state != null && (state.flying || state.settlementPending);
    }

    public void stopAndRemove(String roomCode) {
        roomStates.remove(roomCode);
    }

    public void broadcastAutoCashout(String roomCode, CrashService.CashoutResponse response) {
        if (response == null) return;
        Map<String, Object> message = new HashMap<>();
        message.put("type", "AUTO_CASHOUT");
        message.put("roundId", response.roundId());
        message.put("betId", response.betId());
        message.put("multiplier", response.multiplier());
        message.put("cashoutAmount", response.cashoutAmount());
        message.put("automatic", true);
        safeSend(roomCode, message);
    }

    /**
     * fixedDelay + atomic guard bảo đảm tick không chồng lên nhau khi SQL Server bận.
     * Multiplier luôn tiến trước, còn DB được xử lý best-effort trong transaction ngắn.
     */
    @Scheduled(fixedDelayString = "${crash.tick.ms:100}", initialDelay = 1000L)
    public void broadcastMultiplier() {
        if (!tickRunning.compareAndSet(false, true)) return;
        try {
            CrashRoundState state = roomStates.get(ROOM_CODE);
            if (state == null) return;

            if (state.settlementPending) {
                finalizeRound(state);
                return;
            }
            if (!state.flying) return;

            BigDecimal step = state.currentMultiplier.compareTo(new BigDecimal("2.00")) < 0
                    ? new BigDecimal("0.04")
                    : state.currentMultiplier.compareTo(new BigDecimal("5.00")) < 0
                    ? new BigDecimal("0.07")
                    : new BigDecimal("0.10");
            BigDecimal next = state.currentMultiplier.add(step);
            boolean crashed = next.compareTo(state.crashPoint) >= 0;
            state.currentMultiplier = crashed ? state.crashPoint : next;

            // UI vẫn nhận multiplier 10 Hz, nhưng không cần quét SQL 10 lần/giây.
            // Quét 4 Hz và luôn quét ở tick crash vẫn bảo đảm mọi mức auto-cashout
            // nhỏ hơn crashPoint được xử lý trước settlement.
            long nowNanos = System.nanoTime();
            boolean shouldScanAutoCashout = crashed
                    || nowNanos - state.lastAutoCashoutScanNanos >= 250_000_000L;
            if (shouldScanAutoCashout) {
                state.lastAutoCashoutScanNanos = nowNanos;
                try {
                    crashService.processAutoCashouts(
                            state.roundId,
                            state.currentMultiplier,
                            state.crashPoint
                    );
                } catch (Exception ex) {
                    log.debug("Skipped one auto-cashout tick: {}", ex.getMessage());
                }
            }

            if (crashed) {
                state.flying = false;
                state.settlementPending = true;
                finalizeRound(state);
                return;
            }

            safeSend(ROOM_CODE, Map.of(
                    "type", "MULTIPLIER",
                    "roundId", state.roundId,
                    "multiplier", state.currentMultiplier.setScale(2, RoundingMode.HALF_UP)
            ));
        } catch (Exception ex) {
            // Một tick lỗi không được làm ScheduledTask chết vĩnh viễn.
            log.warn("Temporary Crash tick error: {}", ex.getMessage());
        } finally {
            tickRunning.set(false);
        }
    }

    private void finalizeRound(CrashRoundState state) {
        if (!crashService.completeRound(state.roundId, state.crashPoint)) {
            return; // DB bận: tick kế tiếp sẽ thử lại, room chưa mở ván mới.
        }

        safeSend(ROOM_CODE, Map.of(
                "type", "CRASH",
                "roundId", state.roundId,
                "crashPoint", state.crashPoint.setScale(2, RoundingMode.HALF_UP)
        ));
        roomStates.remove(ROOM_CODE, state);
    }

    private void safeSend(String roomCode, Map<String, ?> message) {
        try {
            messagingTemplate.convertAndSend("/topic/crash/" + roomCode, (Object) message);
        } catch (Exception ex) {
            log.debug("Unable to send Aircraft realtime update: {}", ex.getMessage());
        }
    }
}
