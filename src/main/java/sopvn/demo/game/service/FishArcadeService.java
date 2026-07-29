package sopvn.demo.game.service;

import jakarta.annotation.PostConstruct;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import sopvn.demo.core.service.WalletService;
import sopvn.demo.game.dto.GameInfo;
import sopvn.demo.game.dto.GameRuleOddsConfig;
import sopvn.demo.game.repository.FishArcadeRepository;
import sopvn.demo.game.repository.GameRuleConfigRepository;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

@Service
public class FishArcadeService {

    private static final String GAME_CODE = "FISH_01";
    private static final String APEX_TARGET_CODE = "BOSS_OCEAN_KRAKEN";
    private static final int MAX_ACTIVE_APEX_BOSSES = 2;
    private static final int MAX_TARGETS = 42;
    private static final int MIN_TARGETS = 30;
    private static final int FEED_LIMIT = 12;
    private static final long PLAYER_STALE_SECONDS = 120L;
    private static final long SIMULATION_STEP_MS = 50L;
    private static final long ROOM_BROADCAST_MS = 250L;
    private static final long LOBBY_BROADCAST_MS = 2000L;
    private static final double MAX_SIMULATION_DELTA_SECONDS = 0.20d;
    
    private static final AtomicLong SYNTHETIC_SESSION_ID = new AtomicLong(1_000_000_000L);
    private static final AtomicLong SYNTHETIC_ROUND_ID = new AtomicLong(2_000_000_000L);

    private final GameCatalogService gameCatalogService;
    private final FishArcadeRepository repo;
    private final WalletService walletService;
        private final GameRealtimePublisher realtimePublisher;
    private final GameRuleConfigRepository ruleConfigRepository;
    private final GameConfigActivationService gameConfigActivationService;
    private final ObjectMapper mapper = new ObjectMapper();

    private final Map<String, RoomRuntime> runtimes = new ConcurrentHashMap<>();
    private volatile GameInfo gameInfo;

    public FishArcadeService(GameCatalogService gameCatalogService,
                             FishArcadeRepository repo,
                             WalletService walletService,
                             GameRealtimePublisher realtimePublisher,
                             GameRuleConfigRepository ruleConfigRepository,
                             GameConfigActivationService gameConfigActivationService) {
        this.gameCatalogService = gameCatalogService;
        this.repo = repo;
        this.walletService = walletService;
        this.realtimePublisher = realtimePublisher;
        this.ruleConfigRepository = ruleConfigRepository;
        this.gameConfigActivationService = gameConfigActivationService;
    }

    public record FishLobbyRoom(
            String roomCode,
            String roomName,
            String sceneCode,
            String sceneName,
            long minBet,
            long maxBet,
            int maxPlayers,
            String status,
            long betStep,
            int minCannonLevel,
            int maxCannonLevel,
            long onlinePlayers,
            int targetCount,
            long jackpotSpeed,
            long jackpotMega,
            long jackpotLucky,
            String hotTargetName,
            String hint,
            List<Long> chipOptions,
            Map<String, Object> ruleConfig
    ) {}

    public record FishFireRequest(
            String clientRequestId,
            Integer cannonLevel,
            Long bulletCost,
            String targetInstanceId,
            boolean autoFire,
            boolean lockTarget,
            String fireMode,
            Double clickX,
            Double clickY
    ) {}

    public record FireRequest(
            String targetInstanceId,
            Integer cannonLevel,
            Long bulletCost,
            Integer bulletCount
    ) {}

    public record CannonRequest(Integer level) {}

    public record ToggleRequest(Boolean enabled) {}

    public record LockTargetRequest(String targetInstanceId) {}

    public record FishFireResponse(
            long roundId,
            long roundNo,
            long sessionId,
            long balanceAfter,
            int cannonLevel,
            long bulletCost,
            boolean killed,
            String targetInstanceId,
            String targetCode,
            String targetName,
            String targetGroup,
            long payout,
            long jackpotWin,
            int eventPoints,
            String announcement,
            Map<String, Object> playerState,
            List<Map<String, Object>> jackpots
    ) {}

    public record FishSkillRequest(String skillCode, Double clickX, Double clickY) {}

    public record SkillRequest(String skillCode, Double clickX, Double clickY) {}

    public record FishSkillResponse(
            String skillCode,
            String skillName,
            long balanceAfter,
            long payout,
            int eventPoints,
            String announcement,
            List<String> victimIds,
            Map<String, Object> playerState,
            List<Map<String, Object>> jackpots
    ) {}

    @PostConstruct
    public void init() {
        ensureMetaLoaded();
        loadRooms();
    }

    /**
     * Simulation and network broadcasting are deliberately separated.
     * The simulation runs at 20 Hz so fish positions stay deterministic, while
     * clients receive compact authoritative snapshots at 4 Hz and interpolate
     * locally at the display refresh rate. This keeps animation smooth without
     * flooding Spring, SQL Server or mobile radios with a request every frame.
     */
    @Scheduled(fixedRate = SIMULATION_STEP_MS, initialDelay = 1500L)
    public void simulateTargets() {
        ensureMetaLoaded();
        for (RoomRuntime runtime : runtimes.values()) {
            synchronized (runtime.lock) {
                ensureRound(runtime);
                pruneInactivePlayers(runtime);
                if (runtime.players.isEmpty()) {
                    // Keep every ocean alive even when nobody is inside. A new
                    // player therefore joins an already-running scene instead of
                    // watching a fresh school enter together from the borders.
                    advanceTargets(runtime);
                    ensureTargetPopulation(runtime);
                    continue;
                }
                advanceTargets(runtime);
                ensureTargetPopulation(runtime);
            }
        }
    }

    @Scheduled(fixedRate = ROOM_BROADCAST_MS, initialDelay = 1750L)
    public void publishRoomSnapshots() {
        for (RoomRuntime runtime : runtimes.values()) {
            Map<String, Object> snapshot;
            synchronized (runtime.lock) {
                if (runtime.players.isEmpty()) continue;
                snapshot = buildRoomStateSnapshot(runtime, null, SnapshotMode.REALTIME);
            }
            // Never hold the room lock while serializing/sending over WebSocket.
            realtimePublisher.publishFishRoom(runtime.meta.roomCode(), snapshot);
        }
    }

    @Scheduled(fixedRate = LOBBY_BROADCAST_MS, initialDelay = 2200L)
    public void publishLobbySnapshot() {
        loadRooms();
        for (RoomRuntime runtime : runtimes.values()) {
            synchronized (runtime.lock) {
                refreshJackpots(runtime);
            }
        }
        realtimePublisher.publishFishRooms(listRoomsSnapshot(false));
    }

    @Scheduled(fixedDelay = 5000L, initialDelay = 3000L)
    public void refreshRoomDefinitions() {
        loadRooms();
    }

    public void prepareRoom(String roomCode, long userId) {
        RoomRuntime runtime = getRuntime(roomCode);
        synchronized (runtime.lock) {
            ensureRound(runtime);
            PlayerRuntime player = getOrCreatePlayer(runtime, userId);
            player.lastSeenAt = LocalDateTime.now();
            long sessionId = ensureSession(runtime, userId);
            ensureSessionStatsOnce(runtime, player, sessionId);
            ensureTargetPopulation(runtime);
            refreshJackpots(runtime);
        }
    }

    public List<FishLobbyRoom> listRoomsSnapshot() {
        return listRoomsSnapshot(true);
    }

    private List<FishLobbyRoom> listRoomsSnapshot(boolean refreshDefinitions) {
        if (refreshDefinitions) {
            loadRooms();
        }
        return runtimes.values().stream()
                .map(runtime -> {
                    synchronized (runtime.lock) {
                        ensureRound(runtime);
                        pruneInactivePlayers(runtime);
                        ensureTargetPopulation(runtime);
                        refreshJackpots(runtime);
                        long speed = runtime.readJackpotValue("SPEED");
                        long mega = runtime.readJackpotValue("MEGA");
                        long lucky = runtime.readJackpotValue("LUCKY");
                        SpawnedTarget hot = runtime.targets.stream()
                                .max(Comparator.comparingDouble(SpawnedTarget::averageMultiplier))
                                .orElse(null);
                        return new FishLobbyRoom(
                                runtime.meta.roomCode(),
                                runtime.meta.roomName(),
                                runtime.meta.sceneCode(),
                                runtime.meta.sceneName(),
                                runtime.meta.minBet(),
                                runtime.meta.maxBet(),
                                runtime.meta.maxPlayers() == null ? 0 : runtime.meta.maxPlayers(),
                                normalizeStatus(runtime.meta.status()),
                                runtime.meta.betStep(),
                                runtime.meta.minCannonLevel(),
                                runtime.meta.maxCannonLevel(),
                                runtime.players.size(),
                                runtime.targets.size(),
                                speed,
                                mega,
                                lucky,
                                hot == null ? "Rainbow Fish" : hot.name(),
                                lobbyHint(runtime, hot),
                                chipOptions(runtime),
                                runtime.rulePayload
                        );
                    }
                })
                .sorted(Comparator.comparing(FishLobbyRoom::roomCode))
                .toList();
    }

    private enum SnapshotMode { FULL, MOBILE, REALTIME }

    public Map<String, Object> getRoomStateSnapshot(String roomCode, Long viewerUserId) {
        return getRoomStateSnapshot(roomCode, viewerUserId, SnapshotMode.FULL);
    }

    /** Compact response used by Flutter. It omits duplicated targets/fishes, help
     * pages and the activity feed, reducing JSON parsing and radio time. */
    public Map<String, Object> getMobileRoomStateSnapshot(String roomCode, Long viewerUserId) {
        return getRoomStateSnapshot(roomCode, viewerUserId, SnapshotMode.MOBILE);
    }

    /**
     * Lightweight action acknowledgement for Flutter. The authoritative fire or
     * skill method already calculated the player balance/state, so do not query
     * wallet/session tables a second time for every bullet. Room targets remain
     * compact and the next WebSocket snapshot will reconcile them within 250 ms.
     */
    public Map<String, Object> getMobileActionStateSnapshot(
            String roomCode,
            Map<String, Object> authoritativePlayerState
    ) {
        RoomRuntime runtime = getRuntime(roomCode);
        synchronized (runtime.lock) {
            ensureRound(runtime);
            Map<String, Object> player = authoritativePlayerState == null
                    ? Map.of()
                    : new LinkedHashMap<>(authoritativePlayerState);
            return buildActionStateSnapshot(runtime, player, runtime.announcement);
        }
    }

    private Map<String, Object> getRoomStateSnapshot(String roomCode, Long viewerUserId, SnapshotMode mode) {
        RoomRuntime runtime = getRuntime(roomCode);
        synchronized (runtime.lock) {
            ensureRound(runtime);
            pruneInactivePlayers(runtime);
            ensureTargetPopulation(runtime);
            if (mode != SnapshotMode.REALTIME) {
                refreshJackpots(runtime);
            }
            return buildRoomStateSnapshot(runtime, viewerUserId, mode);
        }
    }

    private Map<String, Object> buildRoomStateSnapshot(RoomRuntime runtime, Long viewerUserId, SnapshotMode mode) {
        Map<String, Object> out = new LinkedHashMap<>();
        long serverTimeMs = System.currentTimeMillis();
        boolean globalFreezeActive = runtime.freezeUntil != null && runtime.freezeUntil.isAfter(LocalDateTime.now());
        List<Map<String, Object>> targetPayload = runtime.targets.stream().map(this::toTargetPayload).toList();

        out.put("serverTimeMs", serverTimeMs);
        out.put("roomCode", runtime.meta.roomCode());
        out.put("roomName", runtime.meta.roomName());
        out.put("sceneCode", runtime.meta.sceneCode());
        out.put("sceneName", runtime.meta.sceneName());
        out.put("phase", "LIVE");
        out.put("roundId", runtime.currentRoundId);
        out.put("roundNo", runtime.currentRoundNo);
        out.put("minBet", runtime.meta.minBet());
        out.put("maxBet", runtime.meta.maxBet());
        out.put("maxPlayers", runtime.meta.maxPlayers() == null ? 0 : runtime.meta.maxPlayers());
        out.put("status", normalizeStatus(runtime.meta.status()));
        out.put("betStep", runtime.meta.betStep());
        out.put("minCannonLevel", runtime.meta.minCannonLevel());
        out.put("maxCannonLevel", runtime.meta.maxCannonLevel());
        if (mode != SnapshotMode.REALTIME) {
            out.put("jackpots", jackpotState(runtime));
        }
        out.put("targets", targetPayload);
        out.put("fishCount", runtime.targets.size());
        out.put("onlinePlayers", runtime.players.size());
        out.put("announcement", runtime.announcement);
        out.put("globalFreezeActive", globalFreezeActive);
        out.put("freezeUntil", runtime.freezeUntil == null ? null : runtime.freezeUntil.toString());

        if (mode != SnapshotMode.REALTIME) {
            out.put("chipOptions", chipOptions(runtime));
            out.put("skills", runtime.skills.stream().map(this::toSkillPayload).toList());
            out.put("ruleConfig", runtime.rulePayload);
        }
        if (mode == SnapshotMode.FULL) {
            out.put("fishes", targetPayload);
            out.put("feed", new ArrayList<>(runtime.feed));
            out.put("banner", bannerText(runtime));
            out.put("roomStats", roomStats(runtime));
            out.put("helpPages", helpPages(runtime));
        }

        if (viewerUserId != null) {
            PlayerRuntime player = getOrCreatePlayer(runtime, viewerUserId);
            player.lastSeenAt = LocalDateTime.now();
            long sessionId = ensureSession(runtime, viewerUserId);
            ensureSessionStatsOnce(runtime, player, sessionId);
            long walletId = ensureWalletId(player, viewerUserId);
            long balance = walletService.getAvailableBalance(walletId);
            out.put("currentBalance", balance);
            Map<String, Object> playerMap = playerState(runtime, player, balance);
            out.put("playerState", playerMap);
            out.put("player", playerMap);
        }
        return out;
    }

    public FishFireResponse fire(String roomCode, long userId, FishFireRequest request) {
        RoomRuntime runtime = getRuntime(roomCode);
        synchronized (runtime.lock) {
            ensureRound(runtime);
            PlayerRuntime player = getOrCreatePlayer(runtime, userId);
            player.lastSeenAt = LocalDateTime.now();
            long sessionId = ensureSession(runtime, userId);
            ensureSessionStatsOnce(runtime, player, sessionId);
            ensureTargetPopulation(runtime);
            refreshJackpots(runtime);

            int cannonLevel = clampInt(request == null ? null : request.cannonLevel(), runtime.meta.minCannonLevel(), runtime.meta.maxCannonLevel(), Math.max(runtime.meta.minCannonLevel(), player.cannonLevel));
            long bulletCost = normalizeBulletCost(runtime, request == null ? null : request.bulletCost(), cannonLevel);
            boolean autoFire = request != null && request.autoFire();
            boolean lockTarget = request != null && request.lockTarget();
            String fireMode = normalizeFireMode(request == null ? null : request.fireMode(), autoFire, lockTarget);

            player.cannonLevel = cannonLevel;
            player.bulletCost = bulletCost;
            player.autoFire = autoFire;
            player.lockTarget = lockTarget;
            if (request != null && request.targetInstanceId() != null && !request.targetInstanceId().isBlank()) {
                player.lockedTargetInstanceId = request.targetInstanceId();
            }

            SpawnedTarget target = resolveTarget(runtime, player, request);
            boolean missedShot = target == null;
            if (missedShot && runtime.targets.isEmpty()) {
                throw new IllegalStateException("The room is loading fish. Please try again later.");
            }

            long walletId = ensureWalletId(player, userId);
            long balance = walletService.getAvailableBalance(walletId);
            if (balance < bulletCost) {
                throw new IllegalStateException("Insufficient balance to fire this bullet.");
            }

            walletService.debit(walletId, "BET", bulletCost, "FISH_FIRE", runtime.currentRoundId, fireId(request));
            contributeJackpots(runtime, bulletCost);
            Map<String, Object> fireMeta = new LinkedHashMap<>();
            if (target != null) {
                fireMeta.put("targetCode", target.targetCode());
                fireMeta.put("targetName", target.name());
                fireMeta.put("targetGroup", target.targetGroup());
                fireMeta.put("instanceId", target.instanceId());
            } else {
                fireMeta.put("targetCode", null);
                fireMeta.put("targetName", "MISS");
                fireMeta.put("targetGroup", "MISS");
                fireMeta.put("instanceId", null);
                fireMeta.put("missedShot", true);
                if (request != null) {
                    fireMeta.put("clickX", request.clickX());
                    fireMeta.put("clickY", request.clickY());
                }
            }
            long fireBatchId = repo.createFireBatch(sessionId, gameInfo.id(), runtime.meta.roomId(), userId, fireMode, cannonLevel, 1, bulletCost,
                    json(fireMeta));

            double explodeChance = target == null ? 0d : computeExplodeChance(target, cannonLevel, bulletCost, player.lockTarget);
            boolean killed = target != null && ThreadLocalRandom.current().nextDouble() < explodeChance;
            long damage = 0L;
            long basePayout = 0L;
            long jackpotWin = 0L;
            int eventPoints = 0;

            player.lightningEnergy = Math.min(player.lightningEnergyCap(runtime), player.lightningEnergy + player.lightningGain(bulletCost));

            if (killed) {
                basePayout = computeBasePayout(target, bulletCost, player);
                eventPoints = Math.max(0, target.eventPointReward());
                jackpotWin = maybeHitJackpot(runtime, target, bulletCost);
                if (basePayout + jackpotWin > 0) {
                    walletService.credit(walletId, "WIN", basePayout + jackpotWin, "FISH_FIRE", runtime.currentRoundId, "FISH_WIN_" + UUID.randomUUID());
                }
                if (eventPoints > 0) {
                    try {
                        repo.addEventPoints(userId, gameInfo.id(), eventPoints, "FISH_KILL", fireBatchId, target.name());
                    } catch (Exception ignored) {
                    }
                }
                runtime.targets.removeIf(t -> Objects.equals(t.instanceId(), target.instanceId()));
                runtime.announcement = target.name() + " was defeated! +" + formatChip(basePayout + jackpotWin) + " chip";
                addFeed(runtime, feedEvent("KILL", target.name() + " +" + formatChip(basePayout + jackpotWin), target.name(), target.targetGroup(), basePayout, jackpotWin, eventPoints));
                try {
                    repo.insertKillLog(fireBatchId, sessionId, gameInfo.id(), runtime.meta.roomId(), userId,
                            target.targetCode(), target.name(), target.targetGroup(), cannonLevel, 1, bulletCost, basePayout,
                            target.jackpotTierCode(), jackpotWin, eventPoints,
                            json(Map.of("damage", damage, "explodeChance", round(explodeChance), "instanceId", target.instanceId(), "remainingHp", target.currentHp)));
                } catch (Exception ignored) {
                }
            } else if (target != null) {
                runtime.announcement = "The net hit " + target.name() + " but did not explode.";
                addFeed(runtime, feedEvent("HIT", "The net hit " + target.name(), target.name(), target.targetGroup(), 0L, 0L, 0));
            } else {
                runtime.announcement = "Shot missed. No fish was caught in the net targeting area.";
                addFeed(runtime, feedEvent("MISS", "Missed shot", null, "MISS", 0L, 0L, 0));
            }

            Map<String, Object> settleMeta = new LinkedHashMap<>();
            settleMeta.put("killed", killed);
            settleMeta.put("targetCode", target == null ? null : target.targetCode());
            settleMeta.put("basePayout", basePayout);
            settleMeta.put("jackpotWin", jackpotWin);
            settleMeta.put("damage", damage);
            settleMeta.put("remainingHp", target == null ? 0 : target.currentHp);
            settleMeta.put("missedShot", missedShot);
            try {
                repo.settleFireBatch(fireBatchId, killed ? 1 : 0, basePayout + jackpotWin,
                        json(settleMeta));
            } catch (Exception ignored) {
            }
            try {
                repo.updateSessionStats(sessionId, 1, bulletCost, basePayout, jackpotWin, killed ? 1 : 0,
                        killed && target != null && "BOSS".equalsIgnoreCase(target.targetGroup()) ? 1 : 0, 0, eventPoints);
            } catch (Exception ignored) {
            }

            long balanceAfter = walletService.getAvailableBalance(walletId);
            return new FishFireResponse(
                    runtime.currentRoundId,
                    runtime.currentRoundNo,
                    sessionId,
                    balanceAfter,
                    cannonLevel,
                    bulletCost,
                    killed,
                    target == null ? null : target.instanceId(),
                    target == null ? null : target.targetCode(),
                    target == null ? null : target.name(),
                    target == null ? null : target.targetGroup(),
                    basePayout,
                    jackpotWin,
                    eventPoints,
                    runtime.announcement,
                    playerState(runtime, player, balanceAfter),
                    jackpotState(runtime)
            );
        }
    }

    public FishSkillResponse useSkill(String roomCode, long userId, FishSkillRequest request) {
        if (request == null || request.skillCode() == null || request.skillCode().isBlank()) {
            throw new IllegalArgumentException("Skill code is required.");
        }
        RoomRuntime runtime = getRuntime(roomCode);
        synchronized (runtime.lock) {
            ensureRound(runtime);
            PlayerRuntime player = getOrCreatePlayer(runtime, userId);
            player.lastSeenAt = LocalDateTime.now();
            long sessionId = ensureSession(runtime, userId);
            ensureSessionStatsOnce(runtime, player, sessionId);
            refreshJackpots(runtime);

            FishArcadeRepository.FishSkillRow skill = runtime.skillMap.get(request.skillCode().trim().toUpperCase(Locale.ROOT));
            if (skill == null) {
                throw new IllegalArgumentException("Skill not found.");
            }
            if (skill.unlockCannonLevel() > player.cannonLevel) {
                throw new IllegalStateException("The cannon level is too low to unlock this skill.");
            }

            LocalDateTime now = LocalDateTime.now();
            LocalDateTime cooldownUntil = player.skillCooldowns.get(skill.skillCode());
            if (cooldownUntil != null && cooldownUntil.isAfter(now)) {
                long sec = Duration.between(now, cooldownUntil).toSeconds();
                throw new IllegalStateException("Skill is on cooldown: " + Math.max(1, sec) + " seconds remaining.");
            }

            long walletId = ensureWalletId(player, userId);
            long balance = walletService.getAvailableBalance(walletId);

            long payout = 0L;
            int eventPoints = 0;
            String skillName = displaySkillName(skill);
            Map<String, Object> result = new LinkedHashMap<>();
            long dynamicChipCost = resolveSkillChipCost(runtime, player, skill);
            if (!"LIGHTNING_NET".equalsIgnoreCase(skill.skillCode())) {
                if (balance < dynamicChipCost) {
                    throw new IllegalStateException("Insufficient balance to use this skill.");
                }
                if (dynamicChipCost > 0) {
                    walletService.debit(walletId, "BET", dynamicChipCost, "FISH_SKILL", runtime.currentRoundId, "FISH_SKILL_" + UUID.randomUUID());
                }
            }
            switch (skill.skillCode()) {
                case "FURY_MODE" -> {
                    ensureTargetPopulation(runtime);
                    double centerX = request.clickX() == null ? 800d : request.clickX();
                    double centerY = request.clickY() == null ? 420d : request.clickY();
                    double blastRadius = 190d;
                    List<SpawnedTarget> victims = runtime.targets.stream()
                            .filter(t -> Math.hypot(t.x - centerX, t.y - centerY) <= blastRadius)
                            .sorted(Comparator
                                    .comparingDouble(SpawnedTarget::averageMultiplier)
                                    .reversed()
                                    .thenComparingDouble(t -> Math.hypot(t.x - centerX, t.y - centerY)))
                            .limit(Math.min(3, runtime.targets.size()))
                            .toList();
                    if (victims.isEmpty()) {
                        victims = runtime.targets.stream()
                                .sorted(Comparator.comparingDouble(t -> Math.hypot(t.x - centerX, t.y - centerY)))
                                .limit(Math.min(3, runtime.targets.size()))
                                .toList();
                    }
                    long roomBet = Math.max(1L, player.bulletCost);
                    for (SpawnedTarget victim : victims) {
                        long single = Math.max(roomBet * 4L, Math.round(roomBet * victim.averageMultiplier() * 0.82d));
                        payout += single;
                        eventPoints += Math.max(1, victim.eventPointReward());
                    }
                    runtime.targets.removeAll(victims);
                    if (payout > 0) {
                        walletService.credit(walletId, "WIN", payout, "FISH_SKILL", runtime.currentRoundId, "FISH_SKILL_WIN_" + UUID.randomUUID());
                    }
                    if (eventPoints > 0) {
                        try {
                            repo.addEventPoints(userId, gameInfo.id(), eventPoints, "FISH_SKILL", runtime.currentRoundId, skillName);
                        } catch (Exception ignored) {
                        }
                    }
                    runtime.announcement = "The torpedo exploded, clearing the fish near the target.";
                    result.put("centerX", centerX);
                    result.put("centerY", centerY);
                    result.put("radius", blastRadius);
                    result.put("victimCount", victims.size());
                    result.put("victimIds", victims.stream().map(SpawnedTarget::instanceId).toList());
                }
                case "FREEZE_BOMB" -> {
                    runtime.freezeUntil = now.plus(Duration.ofMillis(skill.durationMs() == null ? 5000L : Math.max(5000L, skill.durationMs())));
                    runtime.announcement = "The ocean is frozen for 5 seconds.";
                    result.put("freezeUntil", runtime.freezeUntil.toString());
                }
                case "LIGHTNING_NET" -> {
                    long neededEnergy = player.lightningEnergyCap(runtime);
                    if (player.lightningEnergy < neededEnergy) {
                        throw new IllegalStateException("Lightning energy is not fully charged.");
                    }
                    ensureTargetPopulation(runtime);
                    double centerX = request.clickX() == null ? 800d : request.clickX();
                    double centerY = request.clickY() == null ? 360d : request.clickY();
                    double blastRadius = 165d;
                    List<SpawnedTarget> victims = runtime.targets.stream()
                            .sorted(Comparator.comparingDouble(t -> Math.hypot(t.x - centerX, t.y - centerY)))
                            .filter(t -> Math.hypot(t.x - centerX, t.y - centerY) <= blastRadius)
                            .limit(10)
                            .toList();
                    if (victims.isEmpty()) {
                        victims = runtime.targets.stream()
                                .sorted(Comparator.comparingDouble(t -> Math.hypot(t.x - centerX, t.y - centerY)))
                                .limit(Math.min(10, runtime.targets.size()))
                                .toList();
                    }
                    long roomBet = Math.max(1L, Math.max(player.bulletCost, runtime.meta.betStep() * runtime.meta.maxCannonLevel()));
                    for (SpawnedTarget victim : victims) {
                        long single = Math.max(roomBet, Math.round(roomBet * victim.averageMultiplier()));
                        payout += single;
                        eventPoints += Math.max(1, victim.eventPointReward());
                    }
                    player.lightningEnergy = 0L;
                    runtime.targets.removeAll(victims);
                    if (payout > 0) {
                        walletService.credit(walletId, "WIN", payout, "FISH_SKILL", runtime.currentRoundId, "FISH_SKILL_WIN_" + UUID.randomUUID());
                    }
                    if (eventPoints > 0) {
                        try {
                            repo.addEventPoints(userId, gameInfo.id(), eventPoints, "FISH_SKILL", runtime.currentRoundId, skillName);
                        } catch (Exception ignored) {
                        }
                    }
                    runtime.announcement = "10 lightning torpedoes exploded precisely in the targeted area.";
                    result.put("victimCount", victims.size());
                    result.put("victimIds", victims.stream().map(SpawnedTarget::instanceId).toList());
                    result.put("energyUsed", neededEnergy);
                }
                case "DRILL_BULLET" -> {
                    ensureTargetPopulation(runtime);
                    double centerX = request.clickX() == null ? 800d : request.clickX();
                    double centerY = request.clickY() == null ? 360d : request.clickY();
                    double vortexRadius = 210d;
                    List<SpawnedTarget> victims = runtime.targets.stream()
                            .filter(t -> Math.hypot(t.x - centerX, t.y - centerY) <= vortexRadius)
                            .sorted(Comparator
                                    .comparingDouble((SpawnedTarget t) -> t.targetGroupImportance())
                                    .reversed()
                                    .thenComparingDouble(t -> Math.hypot(t.x - centerX, t.y - centerY)))
                            .limit(12)
                            .toList();
                    if (victims.isEmpty()) {
                        victims = runtime.targets.stream()
                                .sorted(Comparator.comparingDouble(t -> Math.hypot(t.x - centerX, t.y - centerY)))
                                .limit(Math.min(8, runtime.targets.size()))
                                .toList();
                    }
                    long roomBet = Math.max(1L, player.bulletCost);
                    for (SpawnedTarget victim : victims) {
                        double payoutFactor = switch (victim.targetGroup.toUpperCase(Locale.ROOT)) {
                            case "BOSS" -> 1.10d;
                            case "JACKPOT", "LEGENDARY" -> 1.02d;
                            case "SPECIAL" -> 0.94d;
                            case "GOLD", "GOLDEN" -> 0.86d;
                            default -> 0.76d;
                        };
                        long single = Math.max(roomBet * 8L, Math.round(roomBet * victim.averageMultiplier() * payoutFactor));
                        payout += single;
                        eventPoints += Math.max(1, victim.eventPointReward());
                    }
                    runtime.targets.removeAll(victims);
                    if (payout > 0) {
                        walletService.credit(walletId, "WIN", payout, "FISH_SKILL", runtime.currentRoundId, "FISH_SKILL_WIN_" + UUID.randomUUID());
                    }
                    if (eventPoints > 0) {
                        try {
                            repo.addEventPoints(userId, gameInfo.id(), eventPoints, "FISH_SKILL", runtime.currentRoundId, skillName);
                        } catch (Exception ignored) {
                        }
                    }
                    runtime.announcement = "Neptune's Whirlpool pulled in and crushed the fish within the targeted area.";
                    result.put("centerX", centerX);
                    result.put("centerY", centerY);
                    result.put("radius", vortexRadius);
                    result.put("victimCount", victims.size());
                    result.put("victimIds", victims.stream().map(SpawnedTarget::instanceId).toList());
                }
                default -> {
                    runtime.announcement = skillName + " is ready.";
                    result.put("ok", true);
                }
            }

            if (skill.cooldownMs() > 0) {
                player.skillCooldowns.put(skill.skillCode(), now.plus(Duration.ofMillis(skill.cooldownMs())));
            }
            try {
                repo.insertSkillUseLog(sessionId, gameInfo.id(), runtime.meta.roomId(), userId, skill.skillCode(), skillName, dynamicChipCost, skill.energyCost(), payout, eventPoints, json(result));
            } catch (Exception ignored) {
            }
            try {
                repo.updateSessionStats(sessionId, 0, dynamicChipCost, payout, 0, 0, 0, 1, eventPoints);
            } catch (Exception ignored) {
            }
            addFeed(runtime, feedEvent("SKILL", skillName, null, null, payout, 0L, eventPoints));

            long balanceAfter = walletService.getAvailableBalance(walletId);
            List<String> victimIds = result.get("victimIds") instanceof List<?> values
                    ? values.stream().map(String::valueOf).toList()
                    : List.of();
            return new FishSkillResponse(skill.skillCode(), skillName, balanceAfter, payout, eventPoints, runtime.announcement,
                    victimIds, playerState(runtime, player, balanceAfter), jackpotState(runtime));
        }
    }

    public FishFireResponse fire(String roomCode, long userId, FireRequest request) {
        FishFireRequest wrapped = new FishFireRequest(
                null,
                request == null ? null : request.cannonLevel(),
                request == null ? null : request.bulletCost(),
                request == null ? null : request.targetInstanceId(),
                false,
                false,
                null,
                null,
                null
        );
        return fire(roomCode, userId, wrapped);
    }

    public FishSkillResponse useSkill(String roomCode, long userId, SkillRequest request) {
        return useSkill(roomCode, userId, new FishSkillRequest(
                request == null ? null : request.skillCode(),
                request == null ? null : request.clickX(),
                request == null ? null : request.clickY()
        ));
    }

    public Map<String, Object> updateCannonLevel(String roomCode, long userId, CannonRequest request) {
        RoomRuntime runtime = getRuntime(roomCode);
        synchronized (runtime.lock) {
            ensureRound(runtime);
            PlayerRuntime player = getOrCreatePlayer(runtime, userId);
            player.lastSeenAt = LocalDateTime.now();
            int level = clampInt(request == null ? null : request.level(), runtime.meta.minCannonLevel(), runtime.meta.maxCannonLevel(), player.cannonLevel);
            player.cannonLevel = level;
            player.bulletCost = normalizeBulletCost(runtime, (long) level * runtime.meta.betStep(), level);
            return actionState(runtime, userId, "Change Cannon Level", "Cannon level changed to Lv " + level + ".");
        }
    }

    public Map<String, Object> toggleAuto(String roomCode, long userId, ToggleRequest request) {
        RoomRuntime runtime = getRuntime(roomCode);
        synchronized (runtime.lock) {
            PlayerRuntime player = getOrCreatePlayer(runtime, userId);
            player.lastSeenAt = LocalDateTime.now();
            player.autoFire = request != null && Boolean.TRUE.equals(request.enabled());
            return actionState(runtime, userId, "Auto Fire", player.autoFire ? "Auto fire enabled." : "Auto fire disabled.");
        }
    }

    public Map<String, Object> toggleLock(String roomCode, long userId, ToggleRequest request) {
        RoomRuntime runtime = getRuntime(roomCode);
        synchronized (runtime.lock) {
            PlayerRuntime player = getOrCreatePlayer(runtime, userId);
            player.lastSeenAt = LocalDateTime.now();
            player.lockTarget = request != null && Boolean.TRUE.equals(request.enabled());
            String message;
            if (!player.lockTarget) {
                player.lockedTargetInstanceId = null;
                message = "Target lock disabled.";
            } else {
                SpawnedTarget target = runtime.targets.stream()
                        .max(Comparator
                                .comparingDouble(SpawnedTarget::targetGroupImportance)
                                .thenComparingDouble(t -> -Math.hypot(t.x - 800d, t.y - 450d)))
                        .orElse(null);
                player.lockedTargetInstanceId = target == null ? null : target.instanceId;
                message = target == null ? "Target lock enabled." : "Locked onto " + target.name + ".";
            }
            return actionState(runtime, userId, "Lock Target", message);
        }
    }

    public Map<String, Object> lockTarget(String roomCode, long userId, LockTargetRequest request) {
        if (request == null || request.targetInstanceId() == null || request.targetInstanceId().isBlank()) {
            throw new IllegalArgumentException("A target is required to lock on.");
        }
        RoomRuntime runtime = getRuntime(roomCode);
        synchronized (runtime.lock) {
            PlayerRuntime player = getOrCreatePlayer(runtime, userId);
            player.lastSeenAt = LocalDateTime.now();
            SpawnedTarget target = runtime.targets.stream()
                    .filter(t -> request.targetInstanceId().equals(t.instanceId))
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("The target is no longer in the room."));
            player.lockTarget = true;
            player.lockedTargetInstanceId = target.instanceId;
            return actionState(runtime, userId, "Lock Target", "Locked onto " + target.name + ".");
        }
    }

    private Map<String, Object> actionState(RoomRuntime runtime, long userId, String title, String message) {
        PlayerRuntime player = getOrCreatePlayer(runtime, userId);
        long walletId = ensureWalletId(player, userId);
        long balance = walletService.getAvailableBalance(walletId);
        Map<String, Object> playerMap = playerState(runtime, player, balance);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("title", title);
        out.put("message", message);
        out.put("delta", 0);
        out.put("state", buildActionStateSnapshot(runtime, playerMap, message));
        return out;
    }

    /**
     * Action acknowledgements intentionally exclude the fish array. Fish
     * movement is owned by the room WebSocket; echoing 30-42 targets on every
     * bullet/cannon click wastes JSON parsing and can rewind animation.
     */
    private Map<String, Object> buildActionStateSnapshot(
            RoomRuntime runtime,
            Map<String, Object> playerMap,
            String announcement
    ) {
        Map<String, Object> state = new LinkedHashMap<>();
        state.put("serverTimeMs", System.currentTimeMillis());
        state.put("roomCode", runtime.meta.roomCode());
        state.put("roomName", runtime.meta.roomName());
        state.put("sceneCode", runtime.meta.sceneCode());
        state.put("sceneName", runtime.meta.sceneName());
        state.put("roundId", runtime.currentRoundId);
        state.put("roundNo", runtime.currentRoundNo);
        state.put("minBet", runtime.meta.minBet());
        state.put("maxBet", runtime.meta.maxBet());
        state.put("betStep", runtime.meta.betStep());
        state.put("minCannonLevel", runtime.meta.minCannonLevel());
        state.put("maxCannonLevel", runtime.meta.maxCannonLevel());
        state.put("announcement", announcement == null ? runtime.announcement : announcement);
        state.put("targets", List.of());
        state.put("playerState", playerMap);
        state.put("player", playerMap);
        Object balance = playerMap.get("balance");
        if (balance != null) state.put("currentBalance", balance);
        return state;
    }

    private long ensureWalletId(PlayerRuntime player, long userId) {
        if (player.walletId > 0L) {
            return player.walletId;
        }
        player.walletId = walletService.ensureWallet(userId);
        return player.walletId;
    }

    private void ensureSessionStatsOnce(RoomRuntime runtime, PlayerRuntime player, long sessionId) {
        if (sessionId <= 0L || player.sessionStatsSessionId == sessionId) {
            return;
        }
        repo.ensureSessionStats(sessionId, gameInfo.id(), runtime.meta.roomId(), player.userId, LocalDateTime.now());
        player.sessionStatsSessionId = sessionId;
    }

    private void ensureMetaLoaded() {
        if (gameInfo == null) {
            gameInfo = gameCatalogService.findByCode(GAME_CODE);
        }
        if (gameInfo == null) {
            throw new IllegalStateException("Game FISH_01 was not found in the catalog.");
        }
    }

    private void loadRooms() {
        List<FishArcadeRepository.FishRoomRow> rooms = repo.listRooms(GAME_CODE);

        java.util.Set<String> activeRoomCodes = rooms.stream()
                .map(FishArcadeRepository.FishRoomRow::roomCode)
                .collect(java.util.stream.Collectors.toSet());

        runtimes.keySet().removeIf(code -> !activeRoomCodes.contains(code));

        for (FishArcadeRepository.FishRoomRow room : rooms) {
            RoomRuntime runtime = runtimes.computeIfAbsent(room.roomCode(), code -> createRoomRuntime(room));
            synchronized (runtime.lock) {
                runtime.meta = room;
            }
        }
    }

    private static String normalizeStatus(String status) {
        if (status == null || status.isBlank()) {
            return "ACTIVE";
        }
        return status.trim().toUpperCase(Locale.ROOT);
    }

    private void refreshRuleConfig(RoomRuntime runtime) {
        if (runtime == null || runtime.meta == null) return;
        try {
            GameRuleOddsConfig cfg = ruleConfigRepository.findForRoom(GAME_CODE, runtime.meta.roomCode());
            runtime.ruleOddsConfig = cfg;
            Map<String, Object> ruleMap = parseJsonMap(cfg == null ? null : cfg.ruleConfigJson());
            Map<String, Object> oddsMap = parseJsonMap(cfg == null ? null : cfg.oddsParamsJson());
            runtime.rulePayload = cfg == null ? Map.of() : cfg.toPayload(ruleMap, oddsMap);
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to finalize the Fish Shooting configuration for the new round. The new round was not opened to prevent using an incorrect configuration.", ex);
        }
    }

    private Map<String, Object> parseJsonMap(String json) {
        if (json == null || json.isBlank()) return Map.of();
        try {
            Map<String, Object> parsed = mapper.readValue(json, new TypeReference<Map<String, Object>>() {});
            return parsed == null ? Map.of() : parsed;
        } catch (Exception ex) {
            return Map.of();
        }
    }

    private RoomRuntime createRoomRuntime(FishArcadeRepository.FishRoomRow room) {
        RoomRuntime runtime = new RoomRuntime(
                room,
                repo.listTargets(GAME_CODE),
                repo.listSkills(GAME_CODE),
                repo.listJackpotTiers(GAME_CODE, room.roomId())
        );
        // Scatter the first school across the visible ocean. Later replacements
        // still enter naturally from a random border.
        ensureTargetPopulation(runtime, true);
        runtime.lastAdvanceNanos = System.nanoTime();
        return runtime;
    }

    private RoomRuntime getRuntime(String roomCode) {
        RoomRuntime runtime = runtimes.get(roomCode);
        if (runtime == null) {
            loadRooms();
            runtime = runtimes.get(roomCode);
        }
        if (runtime == null) {
            throw new IllegalArgumentException("Fish Shooting room not found: " + roomCode);
        }
        return runtime;
    }

    private void ensureRound(RoomRuntime runtime) {
        if (runtime.currentRoundId > 0L) {
            return;
        }

        gameConfigActivationService.activateDueForNextRound(GAME_CODE, runtime.meta.roomCode());
        refreshRuleConfig(runtime);

        long roundId = 0L;
        try {
            roundId = repo.findOrCreateOpenRound(gameInfo.id(), runtime.meta.roomId(), runtime.ruleOddsConfig);
        } catch (Exception ignored) {
            roundId = 0L;
        }

        if (roundId <= 0L) {
            roundId = SYNTHETIC_ROUND_ID.getAndIncrement();
            runtime.currentRoundId = roundId;
            runtime.currentRoundNo = roundId;
            return;
        }

        runtime.currentRoundId = roundId;

        long roundNo = 0L;
        try {
            roundNo = repo.findRoundNo(roundId);
        } catch (Exception ignored) {
            roundNo = 0L;
        }

        runtime.currentRoundNo = roundNo > 0L ? roundNo : roundId;
    }

    private long ensureSession(RoomRuntime runtime, long userId) {
        Long cachedSessionId = runtime.lastSessionByUser.get(userId);
        if (cachedSessionId != null && cachedSessionId > 0L) {
            return cachedSessionId;
        }

        Long dbSessionId = null;
        try {
            dbSessionId = repo.findLatestActiveSessionId(userId, gameInfo.id());
        } catch (Exception ignored) {
            dbSessionId = null;
        }

        long sessionId = dbSessionId != null && dbSessionId > 0L
                ? dbSessionId
                : SYNTHETIC_SESSION_ID.getAndIncrement();

        runtime.lastSessionByUser.put(userId, sessionId);
        return sessionId;
    }

    private PlayerRuntime getOrCreatePlayer(RoomRuntime runtime, long userId) {
        return runtime.players.computeIfAbsent(userId, uid -> {
            int startLevel = Math.max(1, runtime.meta.minCannonLevel());
            long startBulletCost = Math.max(1L, runtime.meta.betStep() * startLevel);
            return new PlayerRuntime(uid, startLevel, startBulletCost);
        });
    }

    private void pruneInactivePlayers(RoomRuntime runtime) {
        LocalDateTime threshold = LocalDateTime.now().minusSeconds(PLAYER_STALE_SECONDS);
        runtime.players.values().removeIf(player -> player.lastSeenAt != null && player.lastSeenAt.isBefore(threshold));
    }

    private void advanceTargets(RoomRuntime runtime) {
        long nowNanos = System.nanoTime();
        if (runtime.lastAdvanceNanos == 0L) {
            runtime.lastAdvanceNanos = nowNanos;
            return;
        }
        double dt = Math.min(
                MAX_SIMULATION_DELTA_SECONDS,
                Math.max(0.001d, (nowNanos - runtime.lastAdvanceNanos) / 1_000_000_000.0d)
        );
        runtime.lastAdvanceNanos = nowNanos;

        LocalDateTime now = LocalDateTime.now();
        boolean frozen = runtime.freezeUntil != null && runtime.freezeUntil.isAfter(now);
        double clockSeconds = nowNanos / 1_000_000_000.0d;
        List<String> removeIds = new ArrayList<>();
        for (SpawnedTarget target : runtime.targets) {
            if (!frozen) {
                target.baseX += target.vx * dt;
                target.baseY += target.vy * dt;
                double sway = Math.sin(clockSeconds * target.pathFreq + target.seed()) * target.pathAmp;
                if ("HORIZONTAL".equals(target.pathType)) {
                    target.x = target.baseX;
                    target.y = clampDouble(target.baseY + sway, 45, 855);
                } else if ("VERTICAL".equals(target.pathType)) {
                    target.x = clampDouble(target.baseX + sway, 40, 1560);
                    target.y = target.baseY;
                } else {
                    double perpendicular = target.heading + Math.PI / 2.0d;
                    target.x = target.baseX + Math.cos(perpendicular) * sway;
                    target.y = target.baseY + Math.sin(perpendicular) * sway;
                }
                target.heading = Math.atan2(target.vy, target.vx);
            }
            if (target.x < -340 || target.x > 1940 || target.y < -280 || target.y > 1180) {
                removeIds.add(target.instanceId);
            }
        }
        if (!removeIds.isEmpty()) {
            runtime.targets.removeIf(t -> removeIds.contains(t.instanceId));
        }
    }

    private void ensureTargetPopulation(RoomRuntime runtime) {
        ensureTargetPopulation(runtime, false);
    }

    private void ensureTargetPopulation(RoomRuntime runtime, boolean scatterInitialSchool) {
        int targetGoal = Math.min(MAX_TARGETS, Math.max(MIN_TARGETS, 30 + runtime.players.size() * 3));
        while (runtime.targets.size() < targetGoal) {
            SpawnedTarget spawned = spawnTarget(runtime, scatterInitialSchool);
            if (spawned == null) {
                // No valid fish type is available to spawn. Stop to prevent an infinite loop.
                break;
            }
            runtime.targets.add(spawned);
        }
    }

    private boolean isApexTargetCode(String targetCode) {
        return APEX_TARGET_CODE.equalsIgnoreCase(targetCode == null ? "" : targetCode.trim());
    }

    private long countActiveApexBosses(RoomRuntime runtime) {
        return runtime.targets.stream()
                .filter(target -> isApexTargetCode(target.targetCode))
                .count();
    }

    private SpawnedTarget spawnTarget(RoomRuntime runtime) {
        return spawnTarget(runtime, false);
    }

    private SpawnedTarget spawnTarget(RoomRuntime runtime, boolean scatterInside) {
        boolean allowApexBoss = countActiveApexBosses(runtime) < MAX_ACTIVE_APEX_BOSSES;
        FishArcadeRepository.FishTargetRow def = weightedTarget(runtime, allowApexBoss);
        if (def == null) {
            return null;
        }
        int hp = nextIntInclusive(def.baseHpMin(), def.baseHpMax());
        String group = def.targetGroup().toUpperCase(Locale.ROOT);
        hp = (int) Math.round(hp * switch (group) {
            case "BOSS" -> 4.2d;
            case "JACKPOT", "LEGENDARY" -> 3.6d;
            case "SPECIAL" -> 3.0d;
            case "GOLD", "GOLDEN" -> 2.6d;
            default -> 2.2d;
        });
        boolean apexKraken = isApexTargetCode(def.targetCode());
        double size = switch (group) {
            // The premium Kraken uses the standard boss size. The aura effect
            // is still rendered separately by the client but no longer triples the fish body size.
            case "BOSS" -> 2.45d;
            case "JACKPOT" -> 2.1d;
            case "SPECIAL" -> 1.65d;
            case "GOLD" -> 1.45d;
            default -> 1.0d;
        };
        // Give every target its own authoritative cruise speed. Wider
        // variance prevents an entire school from moving in lockstep while the
        // client still receives one compact room snapshot.
        double speedVariance = ThreadLocalRandom.current().nextDouble(0.78d, 1.28d);
        double speed = (switch (group) {
            case "BOSS" -> 2.8d;
            case "JACKPOT" -> 3.6d;
            case "SPECIAL" -> 4.8d;
            case "GOLD" -> 5.4d;
            default -> 6.2d;
        } + ThreadLocalRandom.current().nextDouble(0.8d, 2.2d)) * 3.0d * speedVariance;

        String edge = switch (ThreadLocalRandom.current().nextInt(4)) {
            case 0 -> "LEFT";
            case 1 -> "RIGHT";
            case 2 -> "TOP";
            default -> "BOTTOM";
        };
        double x;
        double y;
        double vx;
        double vy;
        String pathType;
        if ("LEFT".equals(edge)) {
            x = -180d;
            y = ThreadLocalRandom.current().nextDouble(80d, 820d);
            vx = speed;
            vy = ThreadLocalRandom.current().nextDouble(-2.8d, 2.8d) * (group.equals("BOSS") ? 0.5d : 1d);
            pathType = ThreadLocalRandom.current().nextDouble() < 0.34d ? "ARC" : "HORIZONTAL";
        } else if ("RIGHT".equals(edge)) {
            x = 1780d;
            y = ThreadLocalRandom.current().nextDouble(80d, 820d);
            vx = -speed;
            vy = ThreadLocalRandom.current().nextDouble(-2.8d, 2.8d) * (group.equals("BOSS") ? 0.5d : 1d);
            pathType = ThreadLocalRandom.current().nextDouble() < 0.34d ? "ARC" : "HORIZONTAL";
        } else if ("TOP".equals(edge)) {
            x = ThreadLocalRandom.current().nextDouble(90d, 1510d);
            y = -160d;
            vx = ThreadLocalRandom.current().nextDouble(-3.2d, 3.2d) * (group.equals("BOSS") ? 0.5d : 1d);
            vy = speed;
            pathType = ThreadLocalRandom.current().nextDouble() < 0.42d ? "ARC" : "VERTICAL";
        } else {
            x = ThreadLocalRandom.current().nextDouble(90d, 1510d);
            y = 1040d;
            vx = ThreadLocalRandom.current().nextDouble(-3.2d, 3.2d) * (group.equals("BOSS") ? 0.5d : 1d);
            vy = -speed;
            pathType = ThreadLocalRandom.current().nextDouble() < 0.42d ? "ARC" : "VERTICAL";
        }

        if (scatterInside) {
            // Preserve the randomly chosen heading/speed but place the initial
            // school at independent visible positions. The Kraken still keeps enough
            // distance from the edge so its aura is not clipped when a new player joins.
            double marginX = apexKraken ? 175d : 110d;
            double marginY = apexKraken ? 120d : 85d;
            x = ThreadLocalRandom.current().nextDouble(marginX, 1600d - marginX);
            y = ThreadLocalRandom.current().nextDouble(marginY, 900d - marginY);
        }

        double seed = ThreadLocalRandom.current().nextDouble(0d, 1000d);
        double amp = switch (group) {
            case "BOSS" -> 10d;
            case "JACKPOT" -> 18d;
            case "SPECIAL" -> 16d;
            default -> 12d;
        };
        double freq = ThreadLocalRandom.current().nextDouble(0.65d, 2.15d);
        double heading = Math.atan2(vy, vx);
        return new SpawnedTarget(
                UUID.randomUUID().toString(), def.targetCode(), def.name(), def.targetGroup(), def.spriteKey(), def.jackpotTierCode(),
                hp, hp, def.payoutMinMult().doubleValue(), def.payoutMaxMult().doubleValue(), def.eventPointReward(), x, y, size, speed,
                vx, vy, heading, pathType, x, y, amp, freq, seed
        );
    }

    private FishArcadeRepository.FishTargetRow weightedTarget(RoomRuntime runtime, boolean allowApexBoss) {
        List<FishArcadeRepository.FishTargetRow> eligibleTargets = runtime.targetSeed.stream()
                .filter(row -> allowApexBoss || !isApexTargetCode(row.targetCode()))
                .toList();
        if (eligibleTargets.isEmpty()) {
            return null;
        }

        long roomPower = Math.max(runtime.meta.maxBet(), runtime.meta.minBet());
        int total = 0;
        List<Integer> weights = new ArrayList<>();
        for (FishArcadeRepository.FishTargetRow row : eligibleTargets) {
            int weight = Math.max(1, row.spawnWeight());
            String group = row.targetGroup().toUpperCase(Locale.ROOT);
            double avg = row.payoutMinMult().doubleValue() + row.payoutMaxMult().doubleValue();
            if (roomPower >= 80) {
                if ("GOLD".equals(group)) weight *= 2;
                if ("SPECIAL".equals(group)) weight *= 3;
                if ("JACKPOT".equals(group)) weight *= 4;
                if ("BOSS".equals(group)) weight *= 4;
            }
            if (roomPower >= 200) {
                if (avg >= 100) weight *= 2;
                if ("JACKPOT".equals(group) || "BOSS".equals(group)) weight *= 2;
            }
            weights.add(weight);
            total += weight;
        }
        int roll = ThreadLocalRandom.current().nextInt(total);
        int acc = 0;
        for (int i = 0; i < eligibleTargets.size(); i++) {
            acc += weights.get(i);
            if (roll < acc) return eligibleTargets.get(i);
        }
        return eligibleTargets.get(0);
    }

    private SpawnedTarget resolveTarget(RoomRuntime runtime, PlayerRuntime player, FishFireRequest request) {
        String targetId = request == null ? null : request.targetInstanceId();
        if ((targetId == null || targetId.isBlank()) && player.lockTarget && player.lockedTargetInstanceId != null) {
            targetId = player.lockedTargetInstanceId;
        }
        if (targetId != null && !targetId.isBlank()) {
            for (SpawnedTarget target : runtime.targets) {
                if (target.instanceId.equals(targetId)) return target;
            }
            if (player.lockTarget && !runtime.targets.isEmpty()) {
                SpawnedTarget fallback = runtime.targets.stream()
                        .max(Comparator
                                .comparingDouble(SpawnedTarget::targetGroupImportance)
                                .thenComparingDouble(t -> -Math.hypot(t.x - 800d, t.y - 450d)))
                        .orElse(null);
                if (fallback != null) {
                    player.lockedTargetInstanceId = fallback.instanceId;
                    return fallback;
                }
            }
        }

        Double clickX = request == null ? null : request.clickX();
        Double clickY = request == null ? null : request.clickY();
        if (clickX != null && clickY != null && !runtime.targets.isEmpty()) {
            double radius = 92d + Math.max(0, player.cannonLevel - 1) * 5d;
            SpawnedTarget nearest = runtime.targets.stream()
                    .min(Comparator.comparingDouble(t -> Math.hypot(t.x - clickX, t.y - clickY)))
                    .orElse(null);
            if (nearest != null) {
                double dist = Math.hypot(nearest.x - clickX, nearest.y - clickY);
                if (dist <= radius) return nearest;
            }
            boolean manualShot = request != null && !request.autoFire() && !request.lockTarget();
            if (manualShot) {
                return null;
            }
        }

        return runtime.targets.stream()
                .min(Comparator.comparingDouble(t -> Math.hypot(t.x - 800d, t.y - 450d)))
                .orElseGet(() -> runtime.targets.isEmpty() ? null : runtime.targets.get(ThreadLocalRandom.current().nextInt(runtime.targets.size())));
    }

    private double firePower(PlayerRuntime player, int cannonLevel, long bulletCost) {
        double buff = 1.0d;
        LocalDateTime now = LocalDateTime.now();
        if (player.furyUntil != null && player.furyUntil.isAfter(now)) buff *= 1.65d;
        if (player.drillUntil != null && player.drillUntil.isAfter(now)) buff *= 1.18d;
        return bulletCost * (0.012d + cannonLevel * 0.0022d) * buff;
    }

    private double killChance(SpawnedTarget target, double power, boolean lockTarget) {
        double ratio = power / Math.max(1d, target.maxHp);
        double chance = 0.03d + ratio * 0.18d;
        if (lockTarget) chance += 0.06d;
        if ("BOSS".equalsIgnoreCase(target.targetGroup)) chance -= 0.08d;
        if ("JACKPOT".equalsIgnoreCase(target.targetGroup)) chance -= 0.10d;
        return clampDouble(chance, 0.015d, 0.42d);
    }

    private double computeExplodeChance(SpawnedTarget target, int cannonLevel, long bulletCost, boolean lockTarget) {
        double avg = target.averageMultiplier();
        double base;
        if (avg <= 5) base = 0.72d;
        else if (avg <= 10) base = 0.58d;
        else if (avg <= 20) base = 0.42d;
        else if (avg <= 40) base = 0.28d;
        else if (avg <= 80) base = 0.18d;
        else if (avg <= 120) base = 0.12d;
        else base = 0.08d;
        double lvBonus = Math.min(0.22d, cannonLevel * 0.015d);
        double betBonus = Math.min(0.08d, bulletCost / (double) Math.max(1L, target.maxHp * 0.12d));
        double lockBonus = lockTarget ? 0.04d : 0d;
        double groupMod = switch (target.targetGroup.toUpperCase(Locale.ROOT)) {
            case "BOSS" -> -0.10d;
            case "JACKPOT" -> -0.08d;
            case "SPECIAL" -> -0.05d;
            default -> 0d;
        };
        double tuned = clampDouble(base + lvBonus + betBonus + lockBonus + groupMod, 0.06d, 0.88d);
        return clampDouble(tuned * 0.5d, 0.03d, 0.44d);
    }

    private double distancePointToSegment(double px, double py, double x1, double y1, double x2, double y2) {
        double dx = x2 - x1;
        double dy = y2 - y1;
        double len2 = dx * dx + dy * dy;
        if (len2 == 0d) return Math.hypot(px - x1, py - y1);
        double t = ((px - x1) * dx + (py - y1) * dy) / len2;
        t = Math.max(0d, Math.min(1d, t));
        double sx = x1 + t * dx;
        double sy = y1 + t * dy;
        return Math.hypot(px - sx, py - sy);
    }

    private long computeDamage(SpawnedTarget target, double power, boolean lockTarget) {
        double mod = ThreadLocalRandom.current().nextDouble(0.14d, 0.24d);
        double damage = power * mod;
        if (lockTarget) damage *= 1.01d;
        if ("BOSS".equalsIgnoreCase(target.targetGroup)) damage *= 0.14d;
        if ("JACKPOT".equalsIgnoreCase(target.targetGroup)) damage *= 0.13d;
        if ("SPECIAL".equalsIgnoreCase(target.targetGroup)) damage *= 0.18d;
        if ("GOLD".equalsIgnoreCase(target.targetGroup) || "GOLDEN".equalsIgnoreCase(target.targetGroup)) damage *= 0.22d;
        return Math.max(1L, Math.round(damage));
    }

    private long computeBasePayout(SpawnedTarget target, long bulletCost, PlayerRuntime player) {
        double mult = nextDoubleInclusive(target.payoutMinMult, target.payoutMaxMult);
        if (player.furyUntil != null && player.furyUntil.isAfter(LocalDateTime.now())) mult *= 1.1d;
        if (player.drillUntil != null && player.drillUntil.isAfter(LocalDateTime.now())) mult *= 1.06d;
        return Math.max(bulletCost, Math.round(mult * bulletCost));
    }

    private long resolveSkillChipCost(RoomRuntime runtime, PlayerRuntime player, FishArcadeRepository.FishSkillRow skill) {
        String code = skill.skillCode() == null ? "" : skill.skillCode().toUpperCase(Locale.ROOT);
        if ("LIGHTNING_NET".equals(code)) return 0L;
        if ("FURY_MODE".equals(code)) return Math.max(skill.chipCost(), player.bulletCost * 40L);
        if ("FREEZE_BOMB".equals(code)) return Math.max(skill.chipCost(), player.bulletCost * 60L);
        if ("DRILL_BULLET".equals(code)) return Math.max(skill.chipCost(), player.bulletCost * 100L);
        return Math.max(0L, skill.chipCost());
    }

    private void contributeJackpots(RoomRuntime runtime, long bulletCost) {
        for (FishArcadeRepository.FishJackpotTierRow tier : runtime.jackpots) {
            if (!tier.active()) continue;
            if (bulletCost < tier.unlockMinBet()) continue;
            long contribution = Math.max(1L, Math.round(bulletCost * tier.contributionRate().doubleValue()));
            repo.addJackpotContribution(tier.id(), contribution);
        }
        refreshJackpots(runtime);
    }

    private long maybeHitJackpot(RoomRuntime runtime, SpawnedTarget target, long bulletCost) {
        if (target.jackpotTierCode == null || target.jackpotTierCode.isBlank()) return 0L;
        FishArcadeRepository.FishJackpotTierRow tier = runtime.findTier(target.jackpotTierCode);
        if (tier == null || bulletCost < tier.unlockMinBet()) return 0L;
        double chance = switch (target.targetGroup.toUpperCase(Locale.ROOT)) {
            case "JACKPOT" -> 0.035d;
            case "BOSS" -> 0.020d;
            default -> 0.008d;
        };
        if (ThreadLocalRandom.current().nextDouble() >= chance) return 0L;
        long current = Math.max(tier.currentPoolBalance(), tier.resetPoolBalance());
        long award = Math.max(tier.resetPoolBalance(), current - tier.resetPoolBalance());
        award = Math.max(award, Math.round(current * 0.55d));
        award = Math.min(award, current);
        repo.resetJackpotAfterWin(tier.id(), tier.resetPoolBalance());
        refreshJackpots(runtime);
        return award;
    }

    private void refreshJackpots(RoomRuntime runtime) {
        runtime.jackpots = new ArrayList<>(repo.listJackpotTiers(GAME_CODE, runtime.meta.roomId()));
    }

    private long normalizeBulletCost(RoomRuntime runtime, Long requested, int cannonLevel) {
        // Bullet cost is always derived by the server from the room configuration and cannon level.
        // Do not trust bulletCost sent by the website/mobile client to prevent request tampering.
        long step = Math.max(1L, runtime.meta.betStep());
        int minLevel = Math.max(1, runtime.meta.minCannonLevel());
        int maxLevel = Math.max(minLevel, runtime.meta.maxCannonLevel());
        int safeLevel = Math.max(minLevel, Math.min(maxLevel, cannonLevel));
        return Math.max(step * minLevel, step * safeLevel);
    }

    private int clampInt(Integer requested, int min, int max, int fallback) {
        int value = requested == null ? fallback : requested;
        if (value < min) value = min;
        if (value > max) value = max;
        return value;
    }

    private String normalizeFireMode(String requested, boolean autoFire, boolean lockTarget) {
        if (requested != null && !requested.isBlank()) return requested.trim().toUpperCase(Locale.ROOT);
        if (autoFire && lockTarget) return "LOCK";
        if (autoFire) return "AUTO";
        return "MANUAL";
    }

    private Map<String, Object> playerState(RoomRuntime runtime, PlayerRuntime player, long balance) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("cannonLevel", player.cannonLevel);
        m.put("bulletCost", player.bulletCost);
        m.put("autoFire", player.autoFire);
        m.put("lockTarget", player.lockTarget);
        m.put("lockedTargetInstanceId", player.lockedTargetInstanceId);
        m.put("lockedTargetId", player.lockedTargetInstanceId);
        m.put("balance", balance);
        m.put("pointBalance", 0);
        m.put("energy", player.lightningEnergy);
        m.put("energyMax", player.lightningEnergyCap(runtime));
        m.put("energyPercent", player.lightningEnergyCap(runtime) <= 0 ? 0 : (int) Math.min(100, Math.round((player.lightningEnergy * 100.0d) / player.lightningEnergyCap(runtime))));
        m.put("minCannonLevel", runtime.meta.minCannonLevel());
        m.put("maxCannonLevel", runtime.meta.maxCannonLevel());
        m.put("furyActive", player.furyUntil != null && player.furyUntil.isAfter(LocalDateTime.now()));
        m.put("drillActive", player.drillUntil != null && player.drillUntil.isAfter(LocalDateTime.now()));
        m.put("freezeActive", runtime.freezeUntil != null && runtime.freezeUntil.isAfter(LocalDateTime.now()));
        Map<String, Object> cooldowns = new LinkedHashMap<>();
        for (Map.Entry<String, LocalDateTime> entry : player.skillCooldowns.entrySet()) {
            long remain = Math.max(0L, Duration.between(LocalDateTime.now(), entry.getValue()).toMillis());
            cooldowns.put(entry.getKey(), remain);
        }
        m.put("cooldowns", cooldowns);
        m.put("skillCosts", Map.of(
                "FURY_MODE", player.bulletCost * 40L,
                "FREEZE_BOMB", player.bulletCost * 60L,
                "DRILL_BULLET", player.bulletCost * 100L,
                "LIGHTNING_NET", 0L
        ));
        return m;
    }

    private List<Map<String, Object>> jackpotState(RoomRuntime runtime) {
        refreshJackpots(runtime);
        return runtime.jackpots.stream().map(tier -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("tierCode", tier.tierCode());
            m.put("name", tier.name());
            m.put("unlockMinBet", tier.unlockMinBet());
            m.put("currentPoolBalance", tier.currentPoolBalance());
            m.put("currentPool", tier.currentPoolBalance());
            m.put("resetPoolBalance", tier.resetPoolBalance());
            m.put("active", tier.active());
            m.put("unlockedInRoom", runtime.meta.maxBet() >= tier.unlockMinBet());
            return m;
        }).toList();
    }

    private String displaySkillName(FishArcadeRepository.FishSkillRow skill) {
        if (skill == null) return "Skill";
        if ("DRILL_BULLET".equalsIgnoreCase(skill.skillCode())) return "Neptune's Whirlpool";
        if ("LIGHTNING_NET".equalsIgnoreCase(skill.skillCode())) return "Lightning Torpedo";
        return skill.name();
    }

    private String displaySkillDescription(FishArcadeRepository.FishSkillRow skill) {
        if (skill == null) return "";
        if ("DRILL_BULLET".equalsIgnoreCase(skill.skillCode())) {
            return "Creates a whirlpool at the selected point, pulling in and crushing fish within the targeted area.";
        }
        if ("LIGHTNING_NET".equalsIgnoreCase(skill.skillCode())) {
            return "Launches 10 large lightning torpedoes into the selected area when the energy bar is full.";
        }
        return skill.description();
    }

    private List<Long> chipOptions(RoomRuntime runtime) {
        long step = Math.max(1L, runtime.meta.betStep());
        return List.of(step, step * 2L, step * 5L, step * 10L, step * 20L, step * 50L).stream()
                .filter(v -> v <= runtime.meta.maxBet())
                .distinct()
                .toList();
    }

    private Map<String, Object> roomStats(RoomRuntime runtime) {
        Map<String, Long> counts = runtime.targets.stream()
                .collect(Collectors.groupingBy(SpawnedTarget::targetGroup, LinkedHashMap::new, Collectors.counting()));
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("byGroup", counts);
        long rare = counts.getOrDefault("SPECIAL", 0L)
                + counts.getOrDefault("BOSS", 0L)
                + counts.getOrDefault("JACKPOT", 0L);
        m.put("rareCount", rare);
        return m;
    }

    private Map<String, Object> toSkillPayload(FishArcadeRepository.FishSkillRow skill) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("skillCode", skill.skillCode());
        m.put("name", displaySkillName(skill));
        m.put("skillType", skill.skillType());
        m.put("energyCost", skill.energyCost());
        m.put("chipCost", skill.chipCost());
        m.put("cooldownMs", skill.cooldownMs());
        m.put("effectValue", skill.effectValue());
        m.put("durationMs", skill.durationMs());
        m.put("unlockCannonLevel", skill.unlockCannonLevel());
        m.put("unlocked", true);
        m.put("description", displaySkillDescription(skill));
        return m;
    }

    private Map<String, Object> toTargetPayload(SpawnedTarget target) {
        Map<String, Object> m = new LinkedHashMap<>();
        double radius = 22d * target.size;
        m.put("instanceId", target.instanceId);
        m.put("id", target.instanceId);
        m.put("targetCode", target.targetCode);
        m.put("name", target.name);
        m.put("targetGroup", target.targetGroup);
        m.put("spriteKey", target.spriteKey);
        m.put("hp", target.currentHp);
        m.put("maxHp", target.maxHp);
        m.put("hpRatio", target.maxHp <= 0 ? 0d : round(target.currentHp * 1.0d / target.maxHp));
        m.put("payoutMinMult", target.payoutMinMult);
        m.put("payoutMaxMult", target.payoutMaxMult);
        m.put("rewardLabel", Math.round(target.averageMultiplier()) + "x");
        m.put("eventPointReward", target.eventPointReward);
        m.put("jackpotTierCode", target.jackpotTierCode);
        m.put("x", target.x);
        m.put("y", target.y);
        m.put("size", target.size);
        m.put("radius", radius);
        m.put("speed", target.speed);
        m.put("vx", target.vx);
        m.put("vy", target.vy);
        m.put("direction", target.vx >= 0 ? 1 : -1);
        m.put("heading", target.heading);
        m.put("pathType", target.pathType);
        m.put("animationStyle", animationStyleFor(target));
        m.put("paletteKey", paletteKeyFor(target));
        m.put("seed", target.seed);
        m.put("pathAmp", target.pathAmp);
        m.put("pathFreq", target.pathFreq);
        m.put("isBoss", "BOSS".equalsIgnoreCase(target.targetGroup));
        m.put("isJackpot", "JACKPOT".equalsIgnoreCase(target.targetGroup));
        return m;
    }


    private String animationStyleFor(SpawnedTarget target) {
        String key = ((target.spriteKey == null ? "" : target.spriteKey) + " "
                + (target.targetCode == null ? "" : target.targetCode) + " "
                + (target.name == null ? "" : target.name)).toLowerCase(Locale.ROOT);
        if (key.contains("jelly") || key.contains("jellyfish")) return "JELLY";
        if (key.contains("turtle") || key.contains("turtle")) return "TURTLE";
        if (key.contains("crab") || key.contains("crab") || key.contains("lobster") || key.contains("shrimp")) return "CRUSTACEAN";
        if (key.contains("squid") || key.contains("squid") || key.contains("octopus")
                || key.contains("kraken") || key.contains("octopus")) return "SQUID";
        if (key.contains("ray") || key.contains("stingray") || key.contains("ray")) return "RAY";
        if (key.contains("dragon") || key.contains("dragon")) return "DRAGON";
        if (key.contains("puffer") || key.contains("puffer")) return "PUFFER";
        return "FISH";
    }

    private String paletteKeyFor(SpawnedTarget target) {
        String group = target.targetGroup == null ? "COMMON" : target.targetGroup.toUpperCase(Locale.ROOT);
        return switch (group) {
            case "BOSS" -> "BOSS_RUBY";
            case "JACKPOT", "LEGENDARY" -> "LEGEND_GOLD";
            case "SPECIAL" -> "SPECIAL_VIOLET";
            case "GOLD", "GOLDEN" -> "GOLDEN";
            default -> Math.floorMod(target.targetCode.hashCode(), 4) == 0 ? "REEF_BLUE"
                    : Math.floorMod(target.targetCode.hashCode(), 4) == 1 ? "CORAL_ORANGE"
                    : Math.floorMod(target.targetCode.hashCode(), 4) == 2 ? "LEAF_GREEN"
                    : "PEARL_PINK";
        };
    }

    private Map<String, List<Map<String, Object>>> helpPages(RoomRuntime runtime) {
        Map<String, List<Map<String, Object>>> pages = new LinkedHashMap<>();
        runtime.targetSeed.stream()
                .sorted(Comparator.comparing(FishArcadeRepository.FishTargetRow::helpPageNo).thenComparing(FishArcadeRepository.FishTargetRow::helpSortOrder))
                .forEach(row -> {
                    String key = String.valueOf(row.helpPageNo());
                    pages.computeIfAbsent(key, k -> new ArrayList<>()).add(helpEntry(row));
                });
        return pages;
    }

    private Map<String, Object> helpEntry(FishArcadeRepository.FishTargetRow row) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("targetCode", row.targetCode());
        m.put("name", row.name());
        m.put("targetGroup", row.targetGroup());
        m.put("description", row.description());
        m.put("rewardLabel", row.payoutMinMult().stripTrailingZeros().toPlainString() + "x - " + row.payoutMaxMult().stripTrailingZeros().toPlainString() + "x");
        m.put("jackpotTierCode", row.jackpotTierCode());
        return m;
    }

    private String bannerText(RoomRuntime runtime) {
        return "SPEED " + formatChip(runtime.readJackpotValue("SPEED"))
                + " • MEGA " + formatChip(runtime.readJackpotValue("MEGA"))
                + " • LUCKY " + formatChip(runtime.readJackpotValue("LUCKY"));
    }

    private String lobbyHint(RoomRuntime runtime, SpawnedTarget hot) {
        String hotName = hot == null ? "Rainbow Fish" : hot.name;
        return hotName + " is currently the hottest target • step " + runtime.meta.betStep() + " chip • cannon 1-" + runtime.meta.maxCannonLevel();
    }

    private Map<String, Object> feedEvent(String type, String text, String targetName, String targetGroup, long payout, long jackpotWin, int eventPoints) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("type", type);
        m.put("text", text);
        m.put("targetName", targetName);
        m.put("targetGroup", targetGroup);
        m.put("basePayout", payout);
        m.put("jackpotWin", jackpotWin);
        m.put("eventPoints", eventPoints);
        m.put("at", LocalDateTime.now().toString());
        return m;
    }

    private void addFeed(RoomRuntime runtime, Map<String, Object> event) {
        runtime.feed.addFirst(event);
        while (runtime.feed.size() > FEED_LIMIT) runtime.feed.removeLast();
    }

    private String fireId(FishFireRequest request) {
        if (request != null && request.clientRequestId() != null && !request.clientRequestId().isBlank()) {
            return request.clientRequestId();
        }
        return "FISH_FIRE_" + UUID.randomUUID();
    }

    private String json(Object value) {
        try {
            return mapper.writeValueAsString(value);
        } catch (Exception ex) {
            return "{}";
        }
    }

    private String formatChip(long value) {
        return String.format(Locale.US, "%,d", value);
    }

    private double round(double v) {
        return new BigDecimal(v).setScale(4, RoundingMode.HALF_UP).doubleValue();
    }

    private double clampDouble(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private int nextIntInclusive(Integer min, Integer max) {
        int a = (min == null ? 1 : min);
        int b = (max == null ? a : max);
        return nextIntInclusive(a, b);
    }

    private int nextIntInclusive(int min, int max) {
        int lo = Math.min(min, max);
        int hi = Math.max(min, max);
        if (lo == hi) {
            return lo;
        }
        return ThreadLocalRandom.current().nextInt(lo, hi + 1);
    }

    private double nextDoubleInclusive(Double min, Double max) {
        double a = (min == null ? 1.0d : min);
        double b = (max == null ? a : max);
        return nextDoubleInclusive(a, b);
    }

    private double nextDoubleInclusive(double min, double max) {
        double lo = Math.min(min, max);
        double hi = Math.max(min, max);
        if (Double.compare(lo, hi) == 0) {
            return lo;
        }
        return ThreadLocalRandom.current().nextDouble(lo, Math.nextUp(hi));
    }

    public synchronized void reloadAdminConfig() {
        ensureMetaLoaded();
        loadRooms();
    }

    private static final class RoomRuntime {
        final Object lock = new Object();
        volatile FishArcadeRepository.FishRoomRow meta;
        final List<FishArcadeRepository.FishTargetRow> targetSeed;
        final List<FishArcadeRepository.FishSkillRow> skills;
        final Map<String, FishArcadeRepository.FishSkillRow> skillMap;
        final Map<Long, Long> lastSessionByUser = new ConcurrentHashMap<>();
        final Map<Long, PlayerRuntime> players = new ConcurrentHashMap<>();
        final List<SpawnedTarget> targets = new ArrayList<>();
        final Deque<Map<String, Object>> feed = new ArrayDeque<>();
        List<FishArcadeRepository.FishJackpotTierRow> jackpots;
        volatile GameRuleOddsConfig ruleOddsConfig;
        volatile Map<String, Object> rulePayload = Map.of();
        volatile long currentRoundId;
        volatile long currentRoundNo;
        volatile long lastAdvanceNanos;
        volatile LocalDateTime freezeUntil;
        volatile String announcement = "The ocean is open. Lock onto a target to hunt larger fish.";

        RoomRuntime(FishArcadeRepository.FishRoomRow meta,
                    List<FishArcadeRepository.FishTargetRow> targetSeed,
                    List<FishArcadeRepository.FishSkillRow> skills,
                    List<FishArcadeRepository.FishJackpotTierRow> jackpots) {
            this.meta = meta;
            this.targetSeed = new ArrayList<>(targetSeed);
            this.skills = new ArrayList<>(skills);
            this.skillMap = skills.stream().collect(Collectors.toMap(
                    s -> s.skillCode().toUpperCase(Locale.ROOT),
                    s -> s,
                    (a, b) -> a,
                    LinkedHashMap::new
            ));
            this.jackpots = new ArrayList<>(jackpots);
        }

        FishArcadeRepository.FishJackpotTierRow findTier(String code) {
            if (code == null) return null;
            return jackpots.stream().filter(t -> code.equalsIgnoreCase(t.tierCode())).findFirst().orElse(null);
        }

        long readJackpotValue(String code) {
            return jackpots.stream()
                    .filter(t -> code.equalsIgnoreCase(t.tierCode()))
                    .mapToLong(FishArcadeRepository.FishJackpotTierRow::currentPoolBalance)
                    .findFirst()
                    .orElse(0L);
        }
    }

    private static final class PlayerRuntime {
        final long userId;
        long walletId;
        long sessionStatsSessionId;
        int cannonLevel;
        long bulletCost;
        boolean autoFire;
        boolean lockTarget;
        String lockedTargetInstanceId;
        LocalDateTime lastSeenAt = LocalDateTime.now();
        LocalDateTime furyUntil;
        LocalDateTime drillUntil;
        long lightningEnergy;
        final Map<String, LocalDateTime> skillCooldowns = new HashMap<>();

        PlayerRuntime(long userId, int cannonLevel, long bulletCost) {
            this.userId = userId;
            this.cannonLevel = cannonLevel;
            this.bulletCost = bulletCost;
        }

        long lightningEnergyCap(RoomRuntime runtime) {
            return Math.max(100L, runtime.meta.maxBet() * 10L);
        }

        long lightningGain(long bulletCost) {
            return Math.max(1L, Math.round(bulletCost * (1.0d + cannonLevel * 0.18d)));
        }

        int cannonLevel() {
            return cannonLevel;
        }
    }

    private static final class SpawnedTarget {
        final String instanceId;
        final String targetCode;
        final String name;
        final String targetGroup;
        final String spriteKey;
        final String jackpotTierCode;
        final long maxHp;
        long currentHp;
        final double payoutMinMult;
        final double payoutMaxMult;
        final int eventPointReward;
        double x;
        double y;
        final double size;
        final double speed;
        double vx;
        double vy;
        double heading;
        final String pathType;
        double baseX;
        double baseY;
        final double pathAmp;
        final double pathFreq;
        final double seed;

        SpawnedTarget(String instanceId, String targetCode, String name, String targetGroup, String spriteKey,
                      String jackpotTierCode, long maxHp, long currentHp, double payoutMinMult, double payoutMaxMult, int eventPointReward,
                      double x, double y, double size, double speed, double vx, double vy, double heading, String pathType,
                      double baseX, double baseY, double pathAmp, double pathFreq, double seed) {
            this.instanceId = instanceId;
            this.targetCode = targetCode;
            this.name = name;
            this.targetGroup = targetGroup;
            this.spriteKey = spriteKey;
            this.jackpotTierCode = jackpotTierCode;
            this.maxHp = maxHp;
            this.currentHp = currentHp;
            this.payoutMinMult = payoutMinMult;
            this.payoutMaxMult = payoutMaxMult;
            this.eventPointReward = eventPointReward;
            this.x = x;
            this.y = y;
            this.size = size;
            this.speed = speed;
            this.vx = vx;
            this.vy = vy;
            this.heading = heading;
            this.pathType = pathType;
            this.baseX = baseX;
            this.baseY = baseY;
            this.pathAmp = pathAmp;
            this.pathFreq = pathFreq;
            this.seed = seed;
        }

        String instanceId() { return instanceId; }
        String targetCode() { return targetCode; }
        String name() { return name; }
        String targetGroup() { return targetGroup; }
        String jackpotTierCode() { return jackpotTierCode; }
        int eventPointReward() { return eventPointReward; }
        double speed() { return speed; }
        double direction() { return vx >= 0 ? 1 : -1; }
        double seed() { return seed; }
        double averageMultiplier() { return (payoutMinMult + payoutMaxMult) / 2.0d; }
        double targetGroupImportance() {
            return switch (String.valueOf(targetGroup).toUpperCase(Locale.ROOT)) {
                case "BOSS" -> 6d;
                case "JACKPOT", "LEGENDARY" -> 5d;
                case "SPECIAL" -> 4d;
                case "GOLD", "GOLDEN" -> 3d;
                default -> 1d;
            } + averageMultiplier() * 0.01d;
        }
    }
}