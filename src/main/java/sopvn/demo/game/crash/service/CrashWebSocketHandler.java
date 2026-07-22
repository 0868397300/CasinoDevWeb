package sopvn.demo.game.crash.service;

import org.springframework.context.annotation.Lazy;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class CrashWebSocketHandler {

    private final SimpMessagingTemplate messagingTemplate;
    private final CrashService crashService;
    private final Map<String, CrashRoundState> roomStates = new ConcurrentHashMap<>();

    public CrashWebSocketHandler(SimpMessagingTemplate messagingTemplate,
                                 @Lazy CrashService crashService) {
        this.messagingTemplate = messagingTemplate;
        this.crashService = crashService;
    }

    public static class CrashRoundState {
        BigDecimal currentMultiplier = BigDecimal.valueOf(1.00);
        boolean isFlying = false;
        BigDecimal crashPoint;
        Long roundId;

        public BigDecimal getCurrentMultiplier() {
            return currentMultiplier;
        }

        public boolean isFlying() {
            return isFlying;
        }

        public BigDecimal getCrashPoint() {
            return crashPoint;
        }

        public Long getRoundId() {
            return roundId;
        }
    }

    public void startFlight(String roomCode, Long roundId, BigDecimal crashPoint) {
        CrashRoundState state = new CrashRoundState();
        state.roundId = roundId;
        state.crashPoint = crashPoint;
        state.currentMultiplier = BigDecimal.valueOf(1.00);
        state.isFlying = true;

        roomStates.put(roomCode, state);

        Map<String, Object> message = new HashMap<>();
        message.put("type", "ROUND_START");
        message.put("roundId", roundId);

        messagingTemplate.convertAndSend("/topic/crash/" + roomCode, (Object) message);
    }

    public CrashRoundState getState(String roomCode) {
        return roomStates.get(roomCode);
    }

    public boolean isRoomFlying(String roomCode) {
        CrashRoundState state = roomStates.get(roomCode);
        return state != null && state.isFlying;
    }

    public void stopAndRemove(String roomCode) {
        roomStates.remove(roomCode);
    }

    public void broadcastAutoCashout(String roomCode, CrashService.CashoutResponse response) {
        if (response == null) {
            return;
        }
        Map<String, Object> message = new HashMap<>();
        message.put("type", "AUTO_CASHOUT");
        message.put("roundId", response.roundId());
        message.put("betId", response.betId());
        message.put("multiplier", response.multiplier());
        message.put("cashoutAmount", response.cashoutAmount());
        message.put("automatic", true);
        messagingTemplate.convertAndSend("/topic/crash/" + roomCode, (Object) message);
    }

    @Scheduled(fixedRate = 100)
    public void broadcastMultiplier() {
        String roomCode = "CRASH_R01";
        CrashRoundState state = roomStates.get(roomCode);
        if (state == null || !state.isFlying) {
            return;
        }

        BigDecimal step = state.currentMultiplier.compareTo(BigDecimal.valueOf(2.00)) < 0
                ? BigDecimal.valueOf(0.04)
                : state.currentMultiplier.compareTo(BigDecimal.valueOf(5.00)) < 0
                    ? BigDecimal.valueOf(0.07)
                    : BigDecimal.valueOf(0.10);

        BigDecimal nextMultiplier = state.currentMultiplier.add(step);

        // Auto cashout được xử lý tại server trước thời điểm CRASH. Nếu một nhịp
        // nhảy qua cả ngưỡng auto và crash point, chỉ các ngưỡng nhỏ hơn crash point
        // mới được trả thưởng.
        crashService.processAutoCashouts(state.roundId, nextMultiplier, state.crashPoint);

        if (nextMultiplier.compareTo(state.crashPoint) >= 0) {
            state.currentMultiplier = state.crashPoint;
            state.isFlying = false;

            crashService.completeRound(state.roundId, state.crashPoint);

            Map<String, Object> message = new HashMap<>();
            message.put("type", "CRASH");
            message.put("roundId", state.roundId);
            message.put("crashPoint", state.crashPoint.setScale(2, RoundingMode.HALF_UP));

            messagingTemplate.convertAndSend("/topic/crash/" + roomCode, (Object) message);

            roomStates.remove(roomCode);
            return;
        }

        state.currentMultiplier = nextMultiplier;
        Map<String, Object> message = new HashMap<>();
        message.put("type", "MULTIPLIER");
        message.put("roundId", state.roundId);
        message.put("multiplier", state.currentMultiplier.setScale(2, RoundingMode.HALF_UP));

        messagingTemplate.convertAndSend("/topic/crash/" + roomCode, (Object) message);
    }
}