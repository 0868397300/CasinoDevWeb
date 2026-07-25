package sopvn.demo.game.crash.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Map;

@Service
public class CrashRoomLoopService {

    public static final String ROOM_CODE = "CRASH_R01";
    private static final int DEFAULT_COUNTDOWN_SECONDS = 5;
    private static final Logger log = LoggerFactory.getLogger(CrashRoomLoopService.class);

    private final CrashService crashService;
    private final CrashWebSocketHandler crashWebSocketHandler;
    private final SimpMessagingTemplate messagingTemplate;

    private volatile boolean initialized = false;
    private volatile Long currentRoundId;
    private volatile int secondsLeft = DEFAULT_COUNTDOWN_SECONDS;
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
        return ROOM_CODE.equals(roomCode) ? currentRoundId : null;
    }

    public int getSecondsLeft(String roomCode) {
        return ROOM_CODE.equals(roomCode) ? Math.max(0, secondsLeft) : 0;
    }

    public String getPhase(String roomCode) {
        if (!ROOM_CODE.equals(roomCode)) return "WAITING";
        CrashWebSocketHandler.CrashRoundState state = crashWebSocketHandler.getState(ROOM_CODE);
        if (state != null && state.isFlying()) return "FLYING";
        if (state != null && state.isSettlementPending()) return "CRASHED";
        if (acceptingBets && currentRoundId != null) return "COUNTDOWN";
        return "WAITING";
    }

    @Scheduled(fixedDelay = 1000L, initialDelay = 1500L)
    public synchronized void roomLoop() {
        try {
            long now = System.currentTimeMillis();
            if (!initialized) {
                initialized = startNewCountdownRound();
                return;
            }

            if (crashWebSocketHandler.isRoomFlying(ROOM_CODE)) return;

            if (!acceptingBets && currentRoundId != null) {
                if (crashCooldownUntil == 0L) crashCooldownUntil = now + 1500L;
                if (now < crashCooldownUntil) return;
                currentRoundId = null;
                secondsLeft = DEFAULT_COUNTDOWN_SECONDS;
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
                    try {
                        BigDecimal crashPoint = crashService.startAutoFlight(currentRoundId);
                        acceptingBets = false;
                        crashWebSocketHandler.startFlight(ROOM_CODE, currentRoundId, crashPoint);
                    } catch (Exception ex) {
                        // DB tạm bận: giữ đúng round và thử khởi động bay ở nhịp sau.
                        secondsLeft = 1;
                        log.debug("Unable to start the flight yet: {}", ex.getMessage());
                    }
                }
            }
        } catch (Exception ex) {
            // Không để scheduler chết và room kẹt WAITING vĩnh viễn.
            log.warn("Temporary Crash room loop error: {}", ex.getMessage());
            if (currentRoundId == null) initialized = false;
        }
    }

    private boolean startNewCountdownRound() {
        try {
            Long newRoundId = crashService.createAutoRound();
            int countdown = crashService.getCountdownSeconds(newRoundId);
            currentRoundId = newRoundId;
            secondsLeft = Math.max(2, countdown);
            acceptingBets = true;
            crashCooldownUntil = 0L;
            broadcastCountdown();
            return true;
        } catch (Exception ex) {
            acceptingBets = false;
            log.debug("Unable to create a new Aircraft round yet: {}", ex.getMessage());
            return false;
        }
    }

    private void broadcastCountdown() {
        try {
            messagingTemplate.convertAndSend("/topic/crash/" + ROOM_CODE, (Object) Map.of(
                    "type", "COUNTDOWN",
                    "roundId", currentRoundId,
                    "secondsLeft", secondsLeft
            ));
        } catch (Exception ignored) {
            // Polling state trên web/mobile vẫn giữ game hoạt động khi realtime gián đoạn.
        }
    }
}
