package sopvn.demo.game.crash.service;

import org.springframework.context.annotation.Lazy;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

@Service
public class CrashRoomLoopService {

    public static final String ROOM_CODE = "CRASH_R01";
    private static final int COUNTDOWN_SECONDS = 5;

    private final CrashService crashService;
    private final CrashWebSocketHandler crashWebSocketHandler;
    private final SimpMessagingTemplate messagingTemplate;

    private volatile boolean initialized = false;
    private volatile Long currentRoundId = null;
    private volatile int secondsLeft = COUNTDOWN_SECONDS;
    private volatile boolean acceptingBets = false;
    private volatile long crashCooldownUntil = 0L;

    public CrashRoomLoopService(@Lazy CrashService crashService,
                                CrashWebSocketHandler crashWebSocketHandler,
                                SimpMessagingTemplate messagingTemplate) {
        this.crashService = crashService;
        this.crashWebSocketHandler = crashWebSocketHandler;
        this.messagingTemplate = messagingTemplate;
    }

    public boolean isAcceptingBets(String roomCode) {
        return ROOM_CODE.equals(roomCode) && acceptingBets && currentRoundId != null;
    }

    public Long getCurrentRoundId(String roomCode) {
        if (!ROOM_CODE.equals(roomCode)) {
            return null;
        }
        return currentRoundId;
    }

    public int getSecondsLeft(String roomCode) {
        if (!ROOM_CODE.equals(roomCode)) {
            return 0;
        }
        return Math.max(0, secondsLeft);
    }

    public String getPhase(String roomCode) {
        if (!ROOM_CODE.equals(roomCode)) {
            return "WAITING";
        }
        if (crashWebSocketHandler.isRoomFlying(ROOM_CODE)) {
            return "FLYING";
        }
        if (acceptingBets && currentRoundId != null) {
            return "COUNTDOWN";
        }
        return "WAITING";
    }

    @Scheduled(fixedRate = 1000)
    public synchronized void roomLoop() {
        long now = System.currentTimeMillis();

        if (!initialized) {
            startNewCountdownRound();
            initialized = true;
            return;
        }

        if (crashWebSocketHandler.isRoomFlying(ROOM_CODE)) {
            return;
        }

        if (!acceptingBets && currentRoundId != null) {
            if (crashCooldownUntil == 0L) {
                crashCooldownUntil = now + 1500;
            }
            if (now < crashCooldownUntil) {
                return;
            }

            currentRoundId = null;
            secondsLeft = COUNTDOWN_SECONDS;
            crashCooldownUntil = 0L;
        }

        if (!acceptingBets && currentRoundId == null) {
            startNewCountdownRound();
            return;
        }

        if (acceptingBets) {
            broadcastCountdown();

            secondsLeft--;
            if (secondsLeft <= 0) {
                acceptingBets = false;
                BigDecimal crashPoint = crashService.startAutoFlight(currentRoundId);
                crashWebSocketHandler.startFlight(ROOM_CODE, currentRoundId, crashPoint);
            }
        }
    }

    private void startNewCountdownRound() {
        currentRoundId = crashService.createAutoRound();
        secondsLeft = crashService.getCountdownSeconds(currentRoundId);
        acceptingBets = true;
        broadcastCountdown();
    }

    private void broadcastCountdown() {
        Map<String, Object> message = new HashMap<>();
        message.put("type", "COUNTDOWN");
        message.put("roundId", currentRoundId);
        message.put("secondsLeft", secondsLeft);

        messagingTemplate.convertAndSend("/topic/crash/" + ROOM_CODE, (Object) message);
    }
}