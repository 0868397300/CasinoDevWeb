package sopvn.demo.mobile.gameplay;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import sopvn.demo.mobile.gameplay.dto.MobileBetPlaceRequest;
import sopvn.demo.mobile.gameplay.dto.MobileBetPlaceResponse;
import sopvn.demo.mobile.gameplay.dto.MobileGameSessionInitRequest;
import sopvn.demo.mobile.gameplay.dto.MobileGameSessionInitResponse;
import sopvn.demo.mobile.gameplay.dto.MobileResultSettleRequest;
import sopvn.demo.mobile.gameplay.dto.MobileResultSettleResponse;

import java.util.Map;

@RestController
@RequestMapping("/api/mobile/gameplay")
public class MobileGameplayApiController {

    private final MobileGameplayService mobileGameplayService;
    private final MobileGameplayBetService mobileGameplayBetService;
    private final MobileGameplayResultService mobileGameplayResultService;

    public MobileGameplayApiController(
            MobileGameplayService mobileGameplayService,
            MobileGameplayBetService mobileGameplayBetService,
            MobileGameplayResultService mobileGameplayResultService
    ) {
        this.mobileGameplayService = mobileGameplayService;
        this.mobileGameplayBetService = mobileGameplayBetService;
        this.mobileGameplayResultService = mobileGameplayResultService;
    }

    @PostMapping("/sessions/init")
    public MobileGameSessionInitResponse initSession(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody MobileGameSessionInitRequest request
    ) {
        return mobileGameplayService.initSession(authorization, request);
    }

    @PostMapping("/bets/place")
    public MobileBetPlaceResponse placeBet(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody MobileBetPlaceRequest request
    ) {
        return mobileGameplayBetService.placeBet(authorization, request);
    }

    @PostMapping("/results/settle")
    public MobileResultSettleResponse settleResult(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody MobileResultSettleRequest request
    ) {
        return mobileGameplayResultService.settleResult(authorization, request);
    }

    @ExceptionHandler(MobileGameplayException.class)
    public ResponseEntity<Map<String, Object>> handleGameplayException(MobileGameplayException ex) {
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
                        "message", "Unable to process mobile gameplay. Please try again."
                ));
    }
}