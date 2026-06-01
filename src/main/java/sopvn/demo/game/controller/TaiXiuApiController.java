package sopvn.demo.game.controller;

import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.web.server.ResponseStatusException;
import sopvn.demo.auth.session.AuthSession;
import sopvn.demo.game.service.TaiXiuService;

import java.io.IOException;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api/games/TAIXIU_01")
public class TaiXiuApiController {

    private final TaiXiuService taiXiuService;

    public TaiXiuApiController(TaiXiuService taiXiuService) {
        this.taiXiuService = taiXiuService;
    }

    @GetMapping("/rooms")
    public ResponseEntity<?> rooms() {
        return ResponseEntity.ok(taiXiuService.listRoomsSnapshot());
    }

    @GetMapping("/rooms/{roomCode}/state")
    public ResponseEntity<?> state(@PathVariable String roomCode, HttpSession session) {
        Long userId = AuthSession.getUserId(session);
        return ResponseEntity.ok(taiXiuService.getRoomStateSnapshot(roomCode, userId));
    }

    @PostMapping("/rooms/{roomCode}/join")
    public ResponseEntity<?> join(@PathVariable String roomCode, HttpSession session) {
        Long userId = AuthSession.getUserId(session);
        if (userId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Vui lòng đăng nhập để vào phòng.");
        }
        try {
            taiXiuService.enterRoom(roomCode, userId);
            return ResponseEntity.ok(taiXiuService.getRoomStateSnapshot(roomCode, userId));
        } catch (IllegalStateException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, ex.getMessage(), ex);
        }
    }

    @PostMapping("/rooms/{roomCode}/leave")
    public ResponseEntity<?> leave(@PathVariable String roomCode, HttpSession session) {
        Long userId = AuthSession.getUserId(session);
        if (userId != null) {
            taiXiuService.leaveRoom(roomCode, userId);
        }
        return ResponseEntity.noContent().build();
    }

    @GetMapping(path = "/rooms/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamRooms() {
        SseEmitter emitter = new SseEmitter(0L);
        var executor = Executors.newSingleThreadExecutor();
        executor.submit(() -> {
            try {
                while (true) {
                    emitter.send(SseEmitter.event()
                            .name("rooms")
                            .data(taiXiuService.listRoomsSnapshot()));
                    TimeUnit.SECONDS.sleep(1);
                }
            } catch (IOException | IllegalStateException ignored) {
                emitter.complete();
            } catch (Exception ignored) {
                emitter.complete();
            } finally {
                executor.shutdownNow();
            }
        });
        emitter.onCompletion(executor::shutdownNow);
        emitter.onTimeout(executor::shutdownNow);
        emitter.onError(err -> executor.shutdownNow());
        return emitter;
    }

    @GetMapping(path = "/rooms/{roomCode}/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamRoom(@PathVariable String roomCode, HttpSession session) {
        Long userId = AuthSession.getUserId(session);
        SseEmitter emitter = new SseEmitter(0L);
        var executor = Executors.newSingleThreadExecutor();
        executor.submit(() -> {
            try {
                while (true) {
                    emitter.send(SseEmitter.event()
                            .name("room")
                            .data(taiXiuService.getRoomStateSnapshot(roomCode, userId)));
                    TimeUnit.SECONDS.sleep(1);
                }
            } catch (IOException | IllegalStateException ignored) {
                emitter.complete();
            } catch (Exception ignored) {
                emitter.complete();
            } finally {
                executor.shutdownNow();
            }
        });
        emitter.onCompletion(executor::shutdownNow);
        emitter.onTimeout(executor::shutdownNow);
        emitter.onError(err -> executor.shutdownNow());
        return emitter;
    }

    @PostMapping("/rooms/{roomCode}/bets")
    public ResponseEntity<?> placeBet(@PathVariable String roomCode,
                                      @RequestBody TaiXiuService.PlaceBetRequest request,
                                      HttpSession session) {
        Long userId = AuthSession.getUserId(session);
        if (userId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Vui lòng đăng nhập để cược.");
        }
        try {
            return ResponseEntity.ok(taiXiuService.placeBet(roomCode, userId, request));
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage(), ex);
        } catch (IllegalStateException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, ex.getMessage(), ex);
        }
    }
}
