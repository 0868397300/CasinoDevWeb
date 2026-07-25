package sopvn.demo.game.crash.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import sopvn.demo.game.service.LeaderBoardService;

import java.util.concurrent.atomic.AtomicBoolean;

/** Gộp các yêu cầu refresh BXH để không chạy truy vấn nặng trong tick 100 ms. */
@Service
public class CrashLeaderboardRefreshService {
    private static final Logger log = LoggerFactory.getLogger(CrashLeaderboardRefreshService.class);
    private static final String GAME_CODE = "CRASH_01";

    private final LeaderBoardService leaderBoardService;
    private final AtomicBoolean pending = new AtomicBoolean(false);
    private final AtomicBoolean running = new AtomicBoolean(false);

    public CrashLeaderboardRefreshService(LeaderBoardService leaderBoardService) {
        this.leaderBoardService = leaderBoardService;
    }

    public void requestRefresh() {
        pending.set(true);
    }

    @Scheduled(fixedDelay = 5_000L, initialDelay = 5_000L)
    public void flushPending() {
        if (!pending.get() || !running.compareAndSet(false, true)) return;
        pending.set(false);
        try {
            leaderBoardService.rebuildDailyLeaderboardByPayout(GAME_CODE);
        } catch (Exception ex) {
            pending.set(true);
            log.debug("Aircraft leaderboard refresh postponed: {}", ex.getMessage());
        } finally {
            running.set(false);
        }
    }
}
