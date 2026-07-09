package sopvn.demo.mobile.realtime;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import sopvn.demo.mobile.auth.MobileAuthException;
import sopvn.demo.mobile.auth.MobileAuthService;
import sopvn.demo.mobile.realtime.dto.MobileRealtimeTestPublishRequest;
import sopvn.demo.mobile.realtime.dto.MobileRealtimeTestPublishResponse;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/mobile/realtime")
public class MobileRealtimeApiController {

    private final MobileAuthService mobileAuthService;
    private final SimpMessagingTemplate messagingTemplate;

    public MobileRealtimeApiController(
            MobileAuthService mobileAuthService,
            SimpMessagingTemplate messagingTemplate
    ) {
        this.mobileAuthService = mobileAuthService;
        this.messagingTemplate = messagingTemplate;
    }

    @GetMapping("/config")
    public Map<String, Object> config() {
        return Map.of(
                "stompEndpoint", "/game-ws/websocket",
                "brokerPrefix", "/topic",
                "sampleTopics", new String[]{
                        "/topic/mobile/test",
                        "/topic/mobile/test/{userId}",
                        "/topic/taixiu/rooms",
                        "/topic/fish/rooms",
                        "/topic/baccarat/tables",
                        "/topic/crash/CRASH_R01"
                }
        );
    }

    @PostMapping("/test-publish")
    public MobileRealtimeTestPublishResponse publishTest(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody MobileRealtimeTestPublishRequest request
    ) {
        MobileAuthService.AccessClaims claims = validateAccessToken(authorization);

        Long userId = claims.userId();
        String topic = request == null
                ? "/topic/mobile/test/" + userId
                : request.normalizedTopic(userId);

        String message = request == null
                ? "Mobile realtime test"
                : request.normalizedMessage();

        String now = OffsetDateTime.now(ZoneOffset.UTC).toString();

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("type", "MOBILE_REALTIME_TEST");
        payload.put("userId", userId);
        payload.put("message", message);
        payload.put("publishedAt", now);
        payload.put("source", "GIAI_DOAN_5_TASK_4");

        messagingTemplate.convertAndSend(topic, (Object) payload);
        return new MobileRealtimeTestPublishResponse(
                topic,
                "MOBILE_REALTIME_TEST",
                message,
                now
        );
    }

    private MobileAuthService.AccessClaims validateAccessToken(String authorization) {
        try {
            return mobileAuthService.validateAccessToken(authorization);
        } catch (MobileAuthException ex) {
            throw ex;
        }
    }

    @ExceptionHandler(MobileAuthException.class)
    public ResponseEntity<Map<String, Object>> handleAuthException(MobileAuthException ex) {
        return ResponseEntity
                .status(HttpStatus.valueOf(ex.getStatusCode()))
                .body(Map.of(
                        "status", ex.getStatusCode(),
                        "message", ex.getMessage()
                ));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleUnexpected(Exception ex) {
        ex.printStackTrace();

        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of(
                        "status", 500,
                        "message", "Không thể publish realtime test."
                ));
    }
}