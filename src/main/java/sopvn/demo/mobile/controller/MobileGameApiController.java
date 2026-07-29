package sopvn.demo.mobile.controller;

import org.springframework.web.bind.annotation.*;
import sopvn.demo.game.repository.GameJdbcRepository;
import sopvn.demo.game.repository.GameRuleConfigRepository;
import sopvn.demo.game.service.GameRoomPresenceService;
import sopvn.demo.game.dto.GameRuleOddsConfig;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/mobile/games")
public class MobileGameApiController {

    private final GameJdbcRepository gameJdbcRepository;
    private final GameRoomPresenceService gameRoomPresenceService;
    private final GameRuleConfigRepository gameRuleConfigRepository;

    public MobileGameApiController(GameJdbcRepository gameJdbcRepository,
                                   GameRoomPresenceService gameRoomPresenceService,
                                   GameRuleConfigRepository gameRuleConfigRepository) {
        this.gameJdbcRepository = gameJdbcRepository;
        this.gameRoomPresenceService = gameRoomPresenceService;
        this.gameRuleConfigRepository = gameRuleConfigRepository;
    }

    @GetMapping("/{code}/rooms")
    public Map<String, Object> listRooms(@PathVariable("code") String gameCode) {
        List<GameJdbcRepository.BaccaratRoomRow> dbRooms = gameJdbcRepository.listBaccaratRooms(gameCode);
        List<Map<String, Object>> rooms = new ArrayList<>();

        for (GameJdbcRepository.BaccaratRoomRow dbRoom : dbRooms) {
            Map<String, Object> room = new HashMap<>();
            room.put("id", dbRoom.roomId());
            room.put("roomId", dbRoom.roomId());
            room.put("gameCode", gameCode);
            room.put("code", dbRoom.roomCode());
            room.put("roomCode", dbRoom.roomCode());
            room.put("name", dbRoom.name());
            room.put("roomName", dbRoom.name());
            room.put("minBet", dbRoom.minBet());
            room.put("maxBet", dbRoom.maxBet());
            room.put("maxPlayers", dbRoom.maxPlayers());
            room.put("currentPlayers", gameRoomPresenceService.countActiveByRoom(dbRoom.roomId()));
            room.put("status", dbRoom.status());
            room.put("mode", dbRoom.mode());
            rooms.add(room);
        }

        Map<String, Object> res = new HashMap<>();
        res.put("ok", true);
        res.put("rooms", rooms);
        return res;
    }

    @GetMapping("/{code}/rules")
    public Map<String, Object> getRules(@PathVariable("code") String gameCode,
                                        @RequestParam(value = "roomCode", required = false) String roomCode) {
        GameRuleOddsConfig config = gameRuleConfigRepository.findForRoom(gameCode, roomCode);
        
        Map<String, Object> res = new HashMap<>();
        res.put("ok", config != null);
        if (config != null) {
            res.put("rulesetId", config.ruleSetId());
            res.put("version", config.ruleSetVersion());
            res.put("configJson", config.ruleConfigJson());
            res.put("oddsProfileId", config.oddsProfileId());
            res.put("oddsProfileCode", config.oddsProfileCode());
            res.put("oddsProfileName", config.oddsProfileName());
            res.put("paramsJson", config.oddsParamsJson());
        } else {
            res.put("message", "Game rule configuration not found.");
        }
        return res;
    }

    @GetMapping("/{code}/results")
    public Map<String, Object> listResults(@PathVariable("code") String gameCode,
                                           @RequestParam(value = "limit", defaultValue = "10") int limit) {
        Map<String, Object> res = new HashMap<>();
        
        Long gameId = gameJdbcRepository.findGameIdByCode(gameCode);
        if (gameId == null) {
            res.put("ok", false);
            res.put("message", "The corresponding game was not found.");
            return res;
        }

        List<GameJdbcRepository.RoundOutcomeRow> dbResults = gameJdbcRepository.findRecentSettledOutcomesByGameId(gameId, limit);
        List<Map<String, Object>> results = new ArrayList<>();

        for (GameJdbcRepository.RoundOutcomeRow dbResult : dbResults) {
            Map<String, Object> result = new HashMap<>();
            result.put("roundNo", dbResult.roundNo());
            result.put("outcomeJson", dbResult.outcomeJson());
            result.put("settledAt", dbResult.settledAt() != null ? dbResult.settledAt().toString() : null);
            results.add(result);
        }

        res.put("ok", true);
        res.put("results", results);
        return res;
    }
}