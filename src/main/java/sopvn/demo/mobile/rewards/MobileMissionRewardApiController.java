package sopvn.demo.mobile.rewards;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import sopvn.demo.client.service.LeaderboardRewardService;
import sopvn.demo.mobile.auth.MobileAuthException;
import sopvn.demo.mobile.auth.MobileAuthService;
import sopvn.demo.promo.service.MissionRewardService;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/mobile/me/rewards")
public class MobileMissionRewardApiController {

    private final MobileAuthService mobileAuthService;
    private final MissionRewardService missionRewardService;
    private final LeaderboardRewardService leaderboardRewardService;

    public MobileMissionRewardApiController(MobileAuthService mobileAuthService,
                                            MissionRewardService missionRewardService,
                                            LeaderboardRewardService leaderboardRewardService) {
        this.mobileAuthService = mobileAuthService;
        this.missionRewardService = missionRewardService;
        this.leaderboardRewardService = leaderboardRewardService;
    }

    @GetMapping
    public Map<String, Object> getRewards(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        MobileAuthService.AccessClaims claims = mobileAuthService.validateAccessToken(authorization);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("ok", true);
        result.put("missionCenter", missionRewardService.getMissionCenter(claims.userId()));
        result.put("leaderboardRewards", leaderboardRewardService.findUserLeaderboardRewards(claims.userId()));
        return result;
    }

    @PostMapping("/missions/{progressId}/claim")
    public MissionRewardService.MissionClaimResult claimMission(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable long progressId) {
        MobileAuthService.AccessClaims claims = mobileAuthService.validateAccessToken(authorization);
        return missionRewardService.claim(claims.userId(), progressId);
    }

    @PostMapping("/leaderboard/{progressId}/claim")
    public Map<String, Object> claimLeaderboard(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable long progressId) {
        MobileAuthService.AccessClaims claims = mobileAuthService.validateAccessToken(authorization);
        String message = leaderboardRewardService.claimLeaderboardReward(claims.userId(), progressId);
        return Map.of("success", true, "message", message);
    }

    @ExceptionHandler(MobileAuthException.class)
    public ResponseEntity<Map<String, Object>> handleAuth(MobileAuthException ex) {
        return ResponseEntity.status(ex.getStatusCode())
                .body(Map.of("ok", false, "message", ex.getMessage()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleBadRequest(IllegalArgumentException ex) {
        return ResponseEntity.badRequest()
                .body(Map.of("ok", false, "message", ex.getMessage()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleUnexpected(Exception ex) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of(
                        "ok", false,
                        "message", "Unable to process the mission. Please try again."
                ));
    }
}