package sopvn.demo.game.controller;

import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.web.server.ResponseStatusException;
import sopvn.demo.auth.session.AuthSession;
import sopvn.demo.game.service.BaccaratAiService;

import java.io.IOException;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api/games/BACCARAT_01")
public class BaccaratApiController {

    private final BaccaratAiService baccaratAiService;

    public BaccaratApiController(BaccaratAiService baccaratAiService) {
        this.baccaratAiService = baccaratAiService;
    }

    @GetMapping("/tables")
    public ResponseEntity<?> tables() {
        return ResponseEntity.ok(baccaratAiService.listTablesSnapshot());
    }

    @GetMapping("/tables/{roomCode}/state")
    public ResponseEntity<?> state(@PathVariable String roomCode, HttpSession session) {
        Long userId = AuthSession.getUserId(session);
        return ResponseEntity.ok(baccaratAiService.getRoomStateSnapshot(roomCode, userId));
    }

    @PostMapping("/tables/{roomCode}/join")
    public ResponseEntity<?> join(@PathVariable String roomCode, HttpSession session) {
        Long userId = AuthSession.getUserId(session);
        if (userId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Vui lòng đăng nhập để vào bàn.");
        }
        try {
            baccaratAiService.enterRoom(roomCode, userId);
            return ResponseEntity.ok(baccaratAiService.getRoomStateSnapshot(roomCode, userId));
        } catch (IllegalStateException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, ex.getMessage(), ex);
        }
    }

    @PostMapping("/tables/{roomCode}/leave")
    public ResponseEntity<?> leave(@PathVariable String roomCode, HttpSession session) {
        Long userId = AuthSession.getUserId(session);
        if (userId != null) {
            baccaratAiService.leaveRoom(roomCode, userId);
        }
        return ResponseEntity.noContent().build();
    }

    @GetMapping(path = "/tables/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamTables() {
        SseEmitter emitter = new SseEmitter(0L);
        var executor = Executors.newSingleThreadExecutor();
        executor.submit(() -> {
            try {
                while (true) {
                    emitter.send(SseEmitter.event()
                            .name("tables")
                            .data(baccaratAiService.listTablesSnapshot()));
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

    @GetMapping(path = "/tables/{roomCode}/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamRoom(@PathVariable String roomCode, HttpSession session) {
        Long userId = AuthSession.getUserId(session);
        SseEmitter emitter = new SseEmitter(0L);
        var executor = Executors.newSingleThreadExecutor();
        executor.submit(() -> {
            try {
                while (true) {
                    emitter.send(SseEmitter.event()
                            .name("room")
                            .data(baccaratAiService.getRoomStateSnapshot(roomCode, userId)));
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

    @PostMapping("/tables/{roomCode}/bets")
    public ResponseEntity<?> placeBet(@PathVariable String roomCode,
                                      @RequestBody BaccaratAiService.PlaceBetRequest request,
                                      HttpSession session) {
        Long userId = AuthSession.getUserId(session);
        if (userId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Vui lòng đăng nhập để cược.");
        }
        try {
            return ResponseEntity.ok(baccaratAiService.placeBet(roomCode, userId, request));
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage(), ex);
        } catch (IllegalStateException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, ex.getMessage(), ex);
        }
    }
}
