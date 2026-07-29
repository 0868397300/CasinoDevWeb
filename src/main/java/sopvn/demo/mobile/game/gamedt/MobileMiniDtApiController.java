package sopvn.demo.mobile.game.gamedt;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import sopvn.demo.gamedt.dto.hilo.HiloActionResponse;
import sopvn.demo.gamedt.dto.hilo.HiloPickRequest;
import sopvn.demo.gamedt.dto.hilo.HiloStartRequest;
import sopvn.demo.gamedt.dto.jewel.JewelStartRequest;
import sopvn.demo.gamedt.dto.jewel.JewelStateResponse;
import sopvn.demo.gamedt.dto.mines.MinesOpenRequest;
import sopvn.demo.gamedt.dto.mines.MinesStartRequest;
import sopvn.demo.gamedt.dto.mines.MinesStateResponse;
import sopvn.demo.gamedt.dto.plinko.PlinkoDropRequest;
import sopvn.demo.gamedt.dto.plinko.PlinkoStateResponse;
import sopvn.demo.gamedt.service.HiLoGameService;
import sopvn.demo.gamedt.service.JewelGameService;
import sopvn.demo.gamedt.service.MinesDtService;
import sopvn.demo.gamedt.service.PlinkoGameService;
import sopvn.demo.mobile.auth.MobileAuthException;
import sopvn.demo.mobile.auth.MobileAuthService;

import java.util.Map;

@RestController
@RequestMapping("/api/mobile/gamedt")
public class MobileMiniDtApiController {

    private final MobileAuthService mobileAuthService;
    private final MinesDtService minesDtService;
    private final JewelGameService jewelGameService;
    private final HiLoGameService hiLoGameService;
    private final PlinkoGameService plinkoGameService;

    public MobileMiniDtApiController(MobileAuthService mobileAuthService,
                                     MinesDtService minesDtService,
                                     JewelGameService jewelGameService,
                                     HiLoGameService hiLoGameService,
                                     PlinkoGameService plinkoGameService) {
        this.mobileAuthService = mobileAuthService;
        this.minesDtService = minesDtService;
        this.jewelGameService = jewelGameService;
        this.hiLoGameService = hiLoGameService;
        this.plinkoGameService = plinkoGameService;
    }

    private long userId(String authorization) {
        return mobileAuthService.validateAccessToken(authorization).userId();
    }

    private String mobileHiloSessionKey(long userId) {
        return "MOBILE:HILO:" + userId;
    }

    @GetMapping("/mines/state")
    public MinesStateResponse minesState(@RequestHeader(value = "Authorization", required = false) String authorization) {
        return minesDtService.state(userId(authorization));
    }

    @PostMapping("/mines/start")
    public MinesStateResponse minesStart(@RequestHeader(value = "Authorization", required = false) String authorization,
                                         @RequestBody MinesStartRequest request) {
        return minesDtService.start(userId(authorization), request);
    }

    @PostMapping("/mines/open")
    public MinesStateResponse minesOpen(@RequestHeader(value = "Authorization", required = false) String authorization,
                                        @RequestBody MinesOpenRequest request) {
        return minesDtService.open(userId(authorization), request);
    }

    @PostMapping("/mines/cashout")
    public MinesStateResponse minesCashout(@RequestHeader(value = "Authorization", required = false) String authorization) {
        return minesDtService.cashout(userId(authorization));
    }

    @GetMapping("/jewel/state")
    public JewelStateResponse jewelState(@RequestHeader(value = "Authorization", required = false) String authorization) {
        return jewelGameService.state(userId(authorization));
    }

    @PostMapping("/jewel/start")
    public JewelStateResponse jewelStart(@RequestHeader(value = "Authorization", required = false) String authorization,
                                         @RequestBody JewelStartRequest request) {
        return jewelGameService.start(userId(authorization), request);
    }

    @PostMapping("/jewel/click")
    public JewelStateResponse jewelClick(@RequestHeader(value = "Authorization", required = false) String authorization) {
        return jewelGameService.click(userId(authorization));
    }

    @PostMapping("/jewel/cashout")
    public JewelStateResponse jewelCashout(@RequestHeader(value = "Authorization", required = false) String authorization) {
        return jewelGameService.cashout(userId(authorization));
    }

    @GetMapping("/hilo/state")
    public HiloActionResponse hiloState(@RequestHeader(value = "Authorization", required = false) String authorization) {
        long uid = userId(authorization);
        return hiLoGameService.getState(mobileHiloSessionKey(uid), uid);
    }

    @PostMapping("/hilo/start")
    public HiloActionResponse hiloStart(@RequestHeader(value = "Authorization", required = false) String authorization,
                                        @RequestBody HiloStartRequest request) {
        long uid = userId(authorization);
        return hiLoGameService.start(mobileHiloSessionKey(uid), uid, request.stake());
    }

    @PostMapping("/hilo/pick")
    public HiloActionResponse hiloPick(@RequestHeader(value = "Authorization", required = false) String authorization,
                                       @RequestBody HiloPickRequest request) {
        long uid = userId(authorization);
        return hiLoGameService.pick(mobileHiloSessionKey(uid), uid, request.option());
    }

    @PostMapping("/hilo/skip")
    public HiloActionResponse hiloSkip(@RequestHeader(value = "Authorization", required = false) String authorization) {
        long uid = userId(authorization);
        return hiLoGameService.skip(mobileHiloSessionKey(uid), uid);
    }

    @PostMapping("/hilo/cashout")
    public HiloActionResponse hiloCashout(@RequestHeader(value = "Authorization", required = false) String authorization) {
        long uid = userId(authorization);
        return hiLoGameService.cashout(mobileHiloSessionKey(uid), uid);
    }

    @GetMapping("/plinko/state")
    public PlinkoStateResponse plinkoState(@RequestHeader(value = "Authorization", required = false) String authorization) {
        return plinkoGameService.getState(userId(authorization));
    }

    @PostMapping("/plinko/drop")
    public PlinkoStateResponse plinkoDrop(@RequestHeader(value = "Authorization", required = false) String authorization,
                                          @RequestBody PlinkoDropRequest request) {
        return plinkoGameService.drop(userId(authorization), request);
    }

    @ExceptionHandler(MobileAuthException.class)
    public ResponseEntity<Map<String, Object>> handleMobileAuth(MobileAuthException ex) {
        return ResponseEntity.status(HttpStatus.valueOf(ex.getStatusCode()))
                .body(Map.of(
                        "status", ex.getStatusCode(),
                        "message", ex.getMessage()
                ));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleError(Exception ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Map.of(
                        "status", 400,
                        "message", ex.getMessage() == null ? "Unable to process the game." : ex.getMessage()
                ));
    }
}