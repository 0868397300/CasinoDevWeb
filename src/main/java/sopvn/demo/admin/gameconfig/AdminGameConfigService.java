package sopvn.demo.admin.gameconfig;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class AdminGameConfigService {
    private static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final GameConfigDefinitionCatalog definitionCatalog;

    public AdminGameConfigService(JdbcTemplate jdbc,
                                  ObjectMapper mapper,
                                  GameConfigDefinitionCatalog definitionCatalog) {
        this.jdbc = jdbc;
        this.mapper = mapper;
        this.definitionCatalog = definitionCatalog;
    }

    public Map<String, GameConfigDefinitionCatalog.Definition> configDefinitions() {
        return definitionCatalog.all();
    }

    public List<Map<String, Object>> games() {
        return jdbc.queryForList("""
            SELECT id, code, name, status
            FROM game.games
            ORDER BY code
        """);
    }

    public Map<String, Object> dashboard() {
        Map<String, Object> m = new LinkedHashMap<>();
        List<Map<String, Object>> summaries = gameSummaries();

        int missingRule = 0;
        int missingBinding = 0;
        int missingOdds = 0;
        int inactive = 0;
        int needsCheck = 0;
        for (Map<String, Object> g : summaries) {
            if (bool(g.get("missing_rule"))) missingRule++;
            if (bool(g.get("missing_binding"))) missingBinding++;
            if (bool(g.get("missing_odds"))) missingOdds++;
            if (bool(g.get("inactive_config"))) inactive++;
            if (!bool(g.get("status_ok"))) needsCheck++;
        }

        m.put("ruleCount", count("SELECT COUNT(1) FROM game.game_rule_sets"));
        m.put("oddsCount", count("SELECT COUNT(1) FROM game.odds_profiles"));
        m.put("bindingCount", count("SELECT COUNT(1) FROM game.game_rule_bindings WHERE status=N'ACTIVE'"));
        m.put("scheduledCount", count("SELECT COUNT(1) FROM game.game_rule_bindings WHERE status=N'SCHEDULED'"));
        m.put("roomOverrideCount", count("SELECT COUNT(1) FROM game.game_rule_bindings WHERE status=N'ACTIVE' AND room_id IS NOT NULL"));
        m.put("missingRuleCount", missingRule);
        m.put("missingBindingCount", missingBinding);
        m.put("missingOddsCount", missingOdds);
        m.put("inactiveBindingCount", inactive);
        m.put("needsCheckCount", needsCheck);
        m.put("gameSummaries", summaries);
        return m;
    }

    private List<Map<String, Object>> gameSummaries() {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map<String, Object> g : games()) {
            long gameId = num(g.get("id")).longValue();
            int ruleCount = count("SELECT COUNT(1) FROM game.game_rule_sets WHERE game_id=" + gameId);
            int activeRuleCount = count("SELECT COUNT(1) FROM game.game_rule_sets WHERE game_id=" + gameId + " AND is_active=1");
            int roomCount = count("SELECT COUNT(1) FROM game.game_rooms WHERE game_id=" + gameId);
            int bindingCount = count("SELECT COUNT(1) FROM game.game_rule_bindings WHERE game_id=" + gameId + " AND status=N'ACTIVE'");
            int scheduledCount = count("SELECT COUNT(1) FROM game.game_rule_bindings WHERE game_id=" + gameId + " AND status=N'SCHEDULED'");
            int overrideCount = count("SELECT COUNT(1) FROM game.game_rule_bindings WHERE game_id=" + gameId + " AND status=N'ACTIVE' AND room_id IS NOT NULL");
            int validOverrideCount = count("""
                SELECT COUNT(DISTINCT b.room_id)
                FROM game.game_rule_bindings b
                JOIN game.game_rule_sets rs ON rs.id=b.ruleset_id AND rs.is_active=1
                JOIN game.odds_profiles op ON op.id=b.odds_profile_id AND op.is_active=1
                JOIN game.game_rooms r ON r.id=b.room_id AND r.game_id=b.game_id
                WHERE b.game_id=""" + gameId + " AND b.status=N'ACTIVE' AND b.room_id IS NOT NULL");
            int defaultValid = count("""
                SELECT COUNT(1)
                FROM game.game_rule_bindings b
                JOIN game.game_rule_sets rs ON rs.id=b.ruleset_id AND rs.is_active=1
                JOIN game.odds_profiles op ON op.id=b.odds_profile_id AND op.is_active=1
                WHERE b.game_id=""" + gameId + " AND b.status=N'ACTIVE' AND b.room_id IS NULL");
            int inactiveCount = count("""
                SELECT COUNT(1)
                FROM game.game_rule_bindings b
                LEFT JOIN game.game_rule_sets rs ON rs.id=b.ruleset_id
                LEFT JOIN game.odds_profiles op ON op.id=b.odds_profile_id
                WHERE b.game_id=""" + gameId + " AND b.status=N'ACTIVE' AND (ISNULL(rs.is_active,0)=0 OR ISNULL(op.is_active,0)=0)");
            int bindingMissingOddsRaw = count("SELECT COUNT(1) FROM game.game_rule_bindings WHERE game_id=" + gameId + " AND status=N'ACTIVE' AND odds_profile_id IS NULL");

            boolean allRoomsHaveValidOverride = roomCount > 0 && validOverrideCount >= roomCount;
            boolean bindingOk = roomCount > 0 ? (defaultValid > 0 || allRoomsHaveValidOverride) : defaultValid > 0;
            boolean missingRule = ruleCount == 0 || activeRuleCount == 0;
            boolean missingBinding = !bindingOk;
            boolean missingOdds = bindingMissingOddsRaw > 0 && !allRoomsHaveValidOverride;
            boolean inactiveConfig = inactiveCount > 0 && !allRoomsHaveValidOverride;

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", gameId);
            row.put("code", g.get("code"));
            row.put("name", g.get("name"));
            row.put("rule_count", ruleCount);
            row.put("active_rule_count", activeRuleCount);
            row.put("binding_count", bindingCount);
            row.put("scheduled_count", scheduledCount);
            row.put("room_count", roomCount);
            row.put("room_override_count", overrideCount);
            row.put("valid_override_count", validOverrideCount);
            row.put("all_rooms_overridden", allRoomsHaveValidOverride);
            row.put("missing_rule", missingRule);
            row.put("missing_binding", missingBinding);
            row.put("missing_odds", missingOdds);
            row.put("inactive_config", inactiveConfig);
            row.put("status_ok", !missingRule && !missingBinding && !missingOdds && !inactiveConfig);
            rows.add(row);
        }
        rows.sort((left, right) -> {
            boolean leftOk = bool(left.get("status_ok"));
            boolean rightOk = bool(right.get("status_ok"));
            if (leftOk != rightOk) return leftOk ? 1 : -1;
            return String.valueOf(left.get("code")).compareToIgnoreCase(String.valueOf(right.get("code")));
        });
        return rows;
    }

    public List<Map<String, Object>> ruleSets(Long gameId) {
        List<Object> args = new ArrayList<>();
        String where = "";
        if (gameId != null) {
            where = " WHERE rs.game_id=? ";
            args.add(gameId);
        }
        List<Map<String, Object>> rows = jdbc.queryForList("""
            SELECT rs.id, rs.game_id, g.code AS game_code, g.name AS game_name,
                   rs.version, rs.config_json, rs.is_active, rs.created_at, rs.row_version,
                   JSON_VALUE(rs.config_json, '$.engine') AS engine,
                   (SELECT COUNT(1) FROM game.game_rule_bindings b WHERE b.ruleset_id=rs.id) AS used_count,
                   (SELECT COUNT(1) FROM game.game_rule_bindings b WHERE b.ruleset_id=rs.id AND b.status IN (N'ACTIVE',N'SCHEDULED')) AS live_used_count
            FROM game.game_rule_sets rs
            JOIN game.games g ON g.id=rs.game_id
        """ + where + " ORDER BY g.code, rs.version DESC", args.toArray());
        return withLockFlag(rows);
    }

    public Map<String, Object> ruleSet(Long id) {
        Map<String, Object> row = jdbc.queryForMap("""
            SELECT rs.id, rs.game_id, g.code AS game_code, g.name AS game_name,
                   rs.version, rs.config_json, rs.is_active, rs.created_at, rs.row_version,
                   JSON_VALUE(rs.config_json, '$.engine') AS engine,
                   (SELECT COUNT(1) FROM game.game_rule_bindings b WHERE b.ruleset_id=rs.id) AS used_count,
                   (SELECT COUNT(1) FROM game.game_rule_bindings b WHERE b.ruleset_id=rs.id AND b.status IN (N'ACTIVE',N'SCHEDULED')) AS live_used_count
            FROM game.game_rule_sets rs
            JOIN game.games g ON g.id=rs.game_id
            WHERE rs.id=?
        """, id);
        row.put("locked", bool(row.get("is_active")) || intValue(row.get("used_count")) > 0);
        return row;
    }

    public List<Map<String, Object>> oddsProfiles() {
        List<Map<String, Object>> rows = jdbc.queryForList("""
            SELECT op.id, op.code, op.name, op.params_json, op.is_active, op.created_at, op.row_version,
                   JSON_VALUE(op.params_json, '$.profileType') AS profile_type,
                   JSON_VALUE(op.params_json, '$.gameCode') AS game_code,
                   (SELECT COUNT(1) FROM game.game_rule_bindings b WHERE b.odds_profile_id=op.id) AS used_count,
                   (SELECT COUNT(1) FROM game.game_rule_bindings b WHERE b.odds_profile_id=op.id AND b.status IN (N'ACTIVE',N'SCHEDULED')) AS live_used_count
            FROM game.odds_profiles op
            ORDER BY op.code
        """);
        return withLockFlag(rows);
    }

    public Map<String, Object> oddsProfile(Long id) {
        Map<String, Object> row = jdbc.queryForMap("""
            SELECT op.id, op.code, op.name, op.params_json, op.is_active, op.created_at, op.row_version,
                   JSON_VALUE(op.params_json, '$.profileType') AS profile_type,
                   JSON_VALUE(op.params_json, '$.gameCode') AS game_code,
                   (SELECT COUNT(1) FROM game.game_rule_bindings b WHERE b.odds_profile_id=op.id) AS used_count,
                   (SELECT COUNT(1) FROM game.game_rule_bindings b WHERE b.odds_profile_id=op.id AND b.status IN (N'ACTIVE',N'SCHEDULED')) AS live_used_count
            FROM game.odds_profiles op
            WHERE op.id=?
        """, id);
        row.put("locked", bool(row.get("is_active")) || intValue(row.get("used_count")) > 0);
        return row;
    }

    private List<Map<String, Object>> withLockFlag(List<Map<String, Object>> rows) {
        for (Map<String, Object> row : rows) {
            row.put("locked", bool(row.get("is_active")) || intValue(row.get("used_count")) > 0);
        }
        return rows;
    }

    public List<Map<String, Object>> roomsByGame(Long gameId) {
        if (gameId == null) return List.of();
        return jdbc.queryForList("""
            SELECT r.id, r.room_code, r.name, r.status, r.min_bet, r.max_bet, r.max_players,
                   frc.scene_code, frc.scene_name
            FROM game.game_rooms r
            LEFT JOIN game.fish_room_configs frc ON frc.room_id=r.id
            WHERE r.game_id=?
            ORDER BY r.room_code
        """, gameId);
    }

    public List<Map<String, Object>> bindings(Long gameId) {
        if (gameId == null) return List.of();
        List<Map<String, Object>> rows = jdbc.queryForList("""
            SELECT b.id, b.game_id, g.code AS game_code, g.name AS game_name,
                   b.room_id, r.room_code, r.name AS room_name, r.status AS room_status,
                   b.ruleset_id, rs.version AS ruleset_version, rs.config_json AS rule_config_json,
                   JSON_VALUE(rs.config_json,'$.engine') AS engine, rs.is_active AS ruleset_active,
                   b.odds_profile_id, op.code AS odds_code, op.name AS odds_name,
                   op.params_json AS odds_params_json, op.is_active AS odds_active,
                   b.status, b.apply_mode, b.effective_from, b.activated_at,
                   b.superseded_at, b.cancelled_at, b.reason, b.created_at,
                   CASE WHEN b.room_id IS NULL THEN 'DEFAULT' ELSE 'ROOM_OVERRIDE' END AS binding_scope
            FROM game.game_rule_bindings b
            JOIN game.games g ON g.id=b.game_id
            LEFT JOIN game.game_rooms r ON r.id=b.room_id
            LEFT JOIN game.game_rule_sets rs ON rs.id=b.ruleset_id
            LEFT JOIN game.odds_profiles op ON op.id=b.odds_profile_id
            WHERE b.game_id=?
            ORDER BY CASE b.status WHEN N'ACTIVE' THEN 0 WHEN N'SCHEDULED' THEN 1 ELSE 2 END,
                     CASE WHEN b.room_id IS NULL THEN 0 ELSE 1 END,
                     ISNULL(b.activated_at,b.created_at) DESC, b.id DESC
        """, gameId);

        boolean defaultNotRequired = allRoomsHaveValidOverride(gameId);
        for (Map<String, Object> row : rows) {
            normalizeDateTime(row, "effective_from");
            normalizeDateTime(row, "activated_at");
            normalizeDateTime(row, "superseded_at");
            normalizeDateTime(row, "cancelled_at");
            normalizeDateTime(row, "created_at");
            row.put("default_not_required", defaultNotRequired
                    && row.get("room_id") == null
                    && "ACTIVE".equalsIgnoreCase(String.valueOf(row.get("status"))));
        }
        return rows;
    }

    private boolean allRoomsHaveValidOverride(Long gameId) {
        int roomCount = count("SELECT COUNT(1) FROM game.game_rooms WHERE game_id=" + gameId);
        if (roomCount <= 0) return false;
        int validOverrideCount = count("""
            SELECT COUNT(DISTINCT b.room_id)
            FROM game.game_rule_bindings b
            JOIN game.game_rule_sets rs ON rs.id=b.ruleset_id AND rs.is_active=1
            JOIN game.odds_profiles op ON op.id=b.odds_profile_id AND op.is_active=1
            JOIN game.game_rooms r ON r.id=b.room_id AND r.game_id=b.game_id
            WHERE b.game_id=""" + gameId + " AND b.status=N'ACTIVE' AND b.room_id IS NOT NULL");
        return validOverrideCount >= roomCount;
    }

    public List<Map<String, Object>> activeRuleSetsByGame(Long gameId) {
        if (gameId == null) return List.of();
        return jdbc.queryForList("""
            SELECT id, version, config_json, JSON_VALUE(config_json,'$.engine') AS engine, is_active
            FROM game.game_rule_sets
            WHERE game_id=? AND is_active=1
            ORDER BY version DESC
        """, gameId);
    }

    public List<Map<String, Object>> activeOddsProfiles(Long gameId) {
        if (gameId == null) return List.of();
        String gameCode = gameCode(gameId);
        if (gameCode == null) return List.of();
        return jdbc.queryForList("""
            SELECT id, code, name, params_json,
                   JSON_VALUE(params_json,'$.profileType') AS profile_type,
                   JSON_VALUE(params_json,'$.gameCode') AS game_code, is_active
            FROM game.odds_profiles
            WHERE is_active=1
              AND JSON_VALUE(params_json,'$.gameCode')=?
            ORDER BY code
        """, gameCode);
    }

    @Transactional
    public Long saveRuleSet(Long id,
                            Long gameId,
                            Integer version,
                            String configJson,
                            boolean active,
                            Long expectedRowVersion) {
        List<String> errors = validateRuleSet(id, gameId, version, configJson);
        if (!errors.isEmpty()) throw new ValidationException(errors);
        String normalized = normalizeJson(configJson);
        if (id == null) {
            return jdbc.queryForObject("""
                INSERT INTO game.game_rule_sets(game_id,version,config_json,is_active,row_version,created_at)
                OUTPUT INSERTED.id
                VALUES(?,?,?,?,0,SYSUTCDATETIME())
            """, Long.class, gameId, version, normalized, active ? 1 : 0);
        }
        if (expectedRowVersion == null) {
            throw new ValidationException(List.of("Thiếu phiên bản dữ liệu của bản nháp. Vui lòng tải lại trang trước khi lưu."));
        }
        int changed = jdbc.update("""
                UPDATE rs
                SET game_id=?,version=?,config_json=?,is_active=?,row_version=rs.row_version+1
                FROM game.game_rule_sets rs
                WHERE rs.id=? AND rs.row_version=? AND rs.is_active=0
                  AND NOT EXISTS (SELECT 1 FROM game.game_rule_bindings b WHERE b.ruleset_id=rs.id)
                """, gameId, version, normalized, active ? 1 : 0, id, expectedRowVersion);
        if (changed == 0) {
            throw new ValidationException(List.of(
                    "Bản nháp đã được quản trị viên khác thay đổi, đã được bật hoặc đã được sử dụng. Vui lòng tải lại trang rồi tạo phiên bản mới nếu cần."));
        }
        return id;
    }

    @Transactional
    public Long cloneRuleSet(Long sourceId) {
        Map<String, Object> src = ruleSet(sourceId);
        Long gameId = num(src.get("game_id")).longValue();
        Integer nextVersion = jdbc.queryForObject(
                "SELECT ISNULL(MAX(version),0)+1 FROM game.game_rule_sets WHERE game_id=?",
                Integer.class,
                gameId);
        return jdbc.queryForObject("""
            INSERT INTO game.game_rule_sets(game_id,version,config_json,is_active,row_version,created_at)
            OUTPUT INSERTED.id
            VALUES(?,?,?,0,0,SYSUTCDATETIME())
        """, Long.class, gameId, nextVersion, String.valueOf(src.get("config_json")));
    }

    @Transactional
    public void toggleRuleSet(Long id, boolean active) {
        if (!active) {
            int live = count("SELECT COUNT(1) FROM game.game_rule_bindings WHERE ruleset_id=" + id + " AND status IN (N'ACTIVE',N'SCHEDULED')");
            if (live > 0) {
                throw new ValidationException(List.of("Không thể tắt luật này vì đang chạy hoặc đang chờ áp dụng. Hãy hủy lịch/chuyển sang phiên bản khác trước."));
            }
        }
        jdbc.update("UPDATE game.game_rule_sets SET is_active=? WHERE id=?", active ? 1 : 0, id);
    }

    @Transactional
    public Long saveOddsProfile(Long id,
                                String gameCode,
                                String code,
                                String name,
                                String paramsJson,
                                boolean active,
                                Long expectedRowVersion) {
        List<String> errors = validateOddsProfile(id, gameCode, code, name, paramsJson);
        if (!errors.isEmpty()) throw new ValidationException(errors);
        String normalized = normalizeJson(paramsJson);
        String normalizedCode = code.trim().toUpperCase(Locale.ROOT);
        if (id == null) {
            return jdbc.queryForObject("""
                INSERT INTO game.odds_profiles(code,name,params_json,is_active,row_version,created_at)
                OUTPUT INSERTED.id
                VALUES(?,?,?,?,0,SYSUTCDATETIME())
            """, Long.class, normalizedCode, name.trim(), normalized, active ? 1 : 0);
        }
        if (expectedRowVersion == null) {
            throw new ValidationException(List.of("Thiếu phiên bản dữ liệu của bản nháp. Vui lòng tải lại trang trước khi lưu."));
        }
        int changed = jdbc.update("""
                UPDATE op
                SET code=?,name=?,params_json=?,is_active=?,row_version=op.row_version+1
                FROM game.odds_profiles op
                WHERE op.id=? AND op.row_version=? AND op.is_active=0
                  AND NOT EXISTS (SELECT 1 FROM game.game_rule_bindings b WHERE b.odds_profile_id=op.id)
                """, normalizedCode, name.trim(), normalized, active ? 1 : 0, id, expectedRowVersion);
        if (changed == 0) {
            throw new ValidationException(List.of(
                    "Bản nháp tỷ lệ đã được quản trị viên khác thay đổi, đã được bật hoặc đã được sử dụng. Vui lòng tải lại trang rồi tạo bản mới nếu cần."));
        }
        return id;
    }

    @Transactional
    public Long cloneOddsProfile(Long sourceId) {
        Map<String, Object> src = oddsProfile(sourceId);
        String code = uniqueOddsCode(String.valueOf(src.get("code")) + "_V");
        return jdbc.queryForObject("""
            INSERT INTO game.odds_profiles(code,name,params_json,is_active,row_version,created_at)
            OUTPUT INSERTED.id
            VALUES(?,?,?,0,0,SYSUTCDATETIME())
        """, Long.class, code, String.valueOf(src.get("name")) + " - Bản nháp", String.valueOf(src.get("params_json")));
    }

    @Transactional
    public void toggleOddsProfile(Long id, boolean active) {
        if (!active) {
            int live = count("SELECT COUNT(1) FROM game.game_rule_bindings WHERE odds_profile_id=" + id + " AND status IN (N'ACTIVE',N'SCHEDULED')");
            if (live > 0) {
                throw new ValidationException(List.of("Không thể tắt bộ tỷ lệ này vì đang chạy hoặc đang chờ áp dụng. Hãy hủy lịch/chuyển sang bộ khác trước."));
            }
        }
        jdbc.update("UPDATE game.odds_profiles SET is_active=? WHERE id=?", active ? 1 : 0, id);
    }

    @Transactional
    public Long scheduleBinding(Long gameId,
                                Long roomId,
                                Long ruleSetId,
                                Long oddsProfileId,
                                String applyMode,
                                String scheduledAt,
                                String reason,
                                boolean confirmed) {
        List<String> errors = validateBinding(gameId, roomId, ruleSetId, oddsProfileId, applyMode, scheduledAt, reason, confirmed);
        if (!errors.isEmpty()) throw new ValidationException(errors);

        LocalDateTime effectiveFrom = resolveEffectiveFrom(applyMode, scheduledAt);
        int pending = roomId == null
                ? jdbc.queryForObject("SELECT COUNT(1) FROM game.game_rule_bindings WHERE game_id=? AND room_id IS NULL AND status=N'SCHEDULED'", Integer.class, gameId)
                : jdbc.queryForObject("SELECT COUNT(1) FROM game.game_rule_bindings WHERE game_id=? AND room_id=? AND status=N'SCHEDULED'", Integer.class, gameId, roomId);
        if (pending > 0) {
            throw new ValidationException(List.of("Phạm vi này đã có một cấu hình chờ áp dụng. Hãy hủy lịch cũ trước khi tạo lịch mới."));
        }

        try {
            Long id = jdbc.queryForObject("""
                INSERT INTO game.game_rule_bindings(
                    game_id,room_id,ruleset_id,odds_profile_id,status,apply_mode,
                    effective_from,reason,row_version,created_at)
                OUTPUT INSERTED.id
                VALUES(?,?,?,?,N'SCHEDULED',?,?,?,?,SYSUTCDATETIME())
            """, Long.class, gameId, roomId, ruleSetId, oddsProfileId,
                    normalizeApplyMode(applyMode), effectiveFrom, reason.trim(), 0L);
            audit("GAME_CONFIG_SCHEDULED", id, "mode=" + normalizeApplyMode(applyMode) + "; " + reason.trim());
            return id;
        } catch (DuplicateKeyException ex) {
            throw new ValidationException(List.of(
                    "Một quản trị viên khác vừa tạo cấu hình chờ cho cùng phạm vi. Vui lòng tải lại trang để kiểm tra trước khi tiếp tục."));
        }
    }

    @Transactional
    public void cancelScheduledBinding(Long id, String reason) {
        int changed = jdbc.update("""
            UPDATE game.game_rule_bindings
            SET status=N'CANCELLED', cancelled_at=SYSUTCDATETIME(),
                reason=CONCAT(ISNULL(reason,N''), N' | Hủy: ', ?), row_version=row_version+1
            WHERE id=? AND status=N'SCHEDULED'
        """, reason == null || reason.isBlank() ? "Admin hủy lịch" : reason.trim(), id);
        if (changed == 0) {
            throw new ValidationException(List.of("Chỉ cấu hình đang chờ mới có thể hủy. Có thể cấu hình này đã được kích hoạt bởi một ván mới."));
        }
        audit("GAME_CONFIG_SCHEDULE_CANCELLED", id, reason == null ? "Admin hủy lịch" : reason.trim());
    }

    public List<String> validateRuleSet(Long id, Long gameId, Integer version, String json) {
        List<String> e = new ArrayList<>();
        if (gameId == null) e.add("Bạn chưa chọn game áp dụng luật vận hành.");
        if (version == null || version <= 0) e.add("Phiên bản phải là số nguyên lớn hơn 0.");
        validateJson(e, json, "Dữ liệu luật vận hành", List.of("engine"));
        if (gameId != null && json != null && !json.isBlank()) {
            String gameCode = gameCode(gameId);
            Map<String, Object> parsed = parseJsonObject(json);
            if (parsed != null) e.addAll(definitionCatalog.validateRule(gameCode, parsed));
        }
        if (gameId != null && version != null) {
            Integer dup = jdbc.queryForObject(
                    "SELECT COUNT(1) FROM game.game_rule_sets WHERE game_id=? AND version=? AND (? IS NULL OR id<>?)",
                    Integer.class, gameId, version, id, id);
            if (dup != null && dup > 0) e.add("Game này đã có luật phiên bản " + version + ". Hãy tạo phiên bản mới cao hơn.");
        }
        if (id != null) {
            Map<String, Object> current = ruleSet(id);
            if (bool(current.get("locked"))) {
                e.add("Bản luật này đã được bật hoặc đã từng được sử dụng nên chỉ được xem. Hãy bấm “Tạo phiên bản mới” để chỉnh sửa an toàn.");
            }
        }
        return e;
    }

    public List<String> validateOddsProfile(Long id, String gameCode, String code, String name, String json) {
        List<String> e = new ArrayList<>();
        if (gameCode == null || gameCode.isBlank()) {
            e.add("Bạn chưa chọn game cho bộ tỷ lệ trả thưởng.");
        } else if (!definitionCatalog.supports(gameCode)) {
            e.add("Game " + gameCode + " chưa được lập trình viên đăng ký biểu mẫu tỷ lệ trả thưởng.");
        }
        if (code == null || code.trim().isBlank()) e.add("Bạn chưa nhập mã tỷ lệ trả thưởng.");
        else if (!code.trim().matches("[A-Za-z0-9_]{3,50}")) e.add("Mã chỉ được gồm chữ, số và dấu gạch dưới, dài 3–50 ký tự.");
        if (name == null || name.trim().isBlank()) e.add("Bạn chưa nhập tên bộ tỷ lệ trả thưởng.");
        validateJson(e, json, "Dữ liệu tỷ lệ trả thưởng", List.of("gameCode"));
        if (gameCode != null && !gameCode.isBlank() && json != null && !json.isBlank()) {
            Map<String, Object> parsed = parseJsonObject(json);
            if (parsed != null) e.addAll(definitionCatalog.validateOdds(gameCode, parsed));
        }
        if (code != null && !code.trim().isBlank()) {
            Integer dup = jdbc.queryForObject(
                    "SELECT COUNT(1) FROM game.odds_profiles WHERE code=? AND (? IS NULL OR id<>?)",
                    Integer.class, code.trim().toUpperCase(Locale.ROOT), id, id);
            if (dup != null && dup > 0) e.add("Mã tỷ lệ này đã tồn tại. Hãy tạo mã phiên bản mới, ví dụ thêm _V2.");
        }
        if (id != null) {
            Map<String, Object> current = oddsProfile(id);
            if (bool(current.get("locked"))) {
                e.add("Bộ tỷ lệ này đã được bật hoặc đã từng được sử dụng nên chỉ được xem. Hãy bấm “Tạo bản mới” để chỉnh sửa an toàn.");
            }
        }
        return e;
    }

    public List<String> validateBinding(Long gameId,
                                        Long roomId,
                                        Long ruleSetId,
                                        Long oddsProfileId,
                                        String applyMode,
                                        String scheduledAt,
                                        String reason,
                                        boolean confirmed) {
        List<String> e = new ArrayList<>();
        if (gameId == null) e.add("Bạn chưa chọn game cần áp dụng cấu hình.");
        if (ruleSetId == null) e.add("Bạn chưa chọn luật vận hành.");
        if (oddsProfileId == null) e.add("Bạn chưa chọn tỷ lệ trả thưởng.");
        String mode = normalizeApplyMode(applyMode);
        if (!List.of("NEXT_ROUND", "SCHEDULED_TIME").contains(mode)) e.add("Thời điểm áp dụng không hợp lệ.");
        if (reason == null || reason.trim().length() < 5) e.add("Vui lòng nhập lý do thay đổi ít nhất 5 ký tự.");
        if (!confirmed) e.add("Bạn cần xác nhận đã kiểm tra cấu hình hiện tại và cấu hình mới.");
        if ("SCHEDULED_TIME".equals(mode)) {
            try {
                LocalDateTime utc = parseVietnamLocalToUtc(scheduledAt);
                if (!utc.isAfter(LocalDateTime.now(ZoneOffset.UTC))) {
                    e.add("Thời điểm lên lịch phải nằm trong tương lai.");
                }
            } catch (Exception ex) {
                e.add("Thời điểm lên lịch không hợp lệ.");
            }
        }
        if (gameId != null && roomId != null) {
            int ok = jdbc.queryForObject("SELECT COUNT(1) FROM game.game_rooms WHERE id=? AND game_id=?", Integer.class, roomId, gameId);
            if (ok == 0) e.add("Phòng được chọn không thuộc game hiện tại.");
        }
        String expectedGameCode = gameId == null ? null : gameCode(gameId);
        if (gameId != null && ruleSetId != null) {
            List<Map<String, Object>> rules = jdbc.queryForList(
                    "SELECT config_json FROM game.game_rule_sets WHERE id=? AND game_id=? AND is_active=1",
                    ruleSetId, gameId);
            if (rules.isEmpty()) {
                e.add("Luật vận hành không thuộc game hiện tại hoặc chưa được cho phép sử dụng.");
            } else {
                Map<String, Object> parsedRule = parseJsonObject(String.valueOf(rules.get(0).get("config_json")));
                if (parsedRule == null) {
                    e.add("Luật vận hành được chọn có JSON không hợp lệ. Hãy tạo phiên bản mới trước khi áp dụng.");
                } else {
                    e.addAll(definitionCatalog.validateRule(expectedGameCode, parsedRule));
                }
            }
        }
        if (oddsProfileId != null) {
            List<Map<String, Object>> oddsRows = jdbc.queryForList(
                    "SELECT params_json FROM game.odds_profiles WHERE id=? AND is_active=1",
                    oddsProfileId);
            if (oddsRows.isEmpty()) {
                e.add("Tỷ lệ trả thưởng đã bị tắt hoặc không tồn tại.");
            } else if (gameId != null) {
                Map<String, Object> parsedOdds = parseJsonObject(String.valueOf(oddsRows.get(0).get("params_json")));
                if (parsedOdds == null) {
                    e.add("Bộ tỷ lệ được chọn có JSON không hợp lệ. Hãy tạo bộ tỷ lệ mới trước khi áp dụng.");
                } else {
                    String oddsGameCode = parsedOdds.get("gameCode") == null ? null : String.valueOf(parsedOdds.get("gameCode"));
                    if (oddsGameCode == null || !oddsGameCode.equalsIgnoreCase(expectedGameCode)) {
                        e.add("Bộ tỷ lệ được chọn không thuộc game " + expectedGameCode + ". Hãy tạo bộ tỷ lệ mới đúng game ở Bước 2.");
                    } else {
                        e.addAll(definitionCatalog.validateOdds(expectedGameCode, parsedOdds));
                    }
                }
            }
        }
        if (gameId != null && ruleSetId != null && oddsProfileId != null) {
            int unchanged = roomId == null
                    ? jdbc.queryForObject("""
                            SELECT COUNT(1) FROM game.game_rule_bindings
                            WHERE game_id=? AND room_id IS NULL AND status=N'ACTIVE'
                              AND ruleset_id=? AND odds_profile_id=?
                            """, Integer.class, gameId, ruleSetId, oddsProfileId)
                    : jdbc.queryForObject("""
                            SELECT COUNT(1) FROM game.game_rule_bindings
                            WHERE game_id=? AND room_id=? AND status=N'ACTIVE'
                              AND ruleset_id=? AND odds_profile_id=?
                            """, Integer.class, gameId, roomId, ruleSetId, oddsProfileId);
            if (unchanged > 0) {
                e.add("Luật và tỷ lệ được chọn đang là cấu hình hiện tại của phạm vi này, không cần tạo lịch mới.");
            }
        }
        return e;
    }

    private LocalDateTime resolveEffectiveFrom(String applyMode, String scheduledAt) {
        if ("SCHEDULED_TIME".equals(normalizeApplyMode(applyMode))) {
            return parseVietnamLocalToUtc(scheduledAt);
        }
        return LocalDateTime.now(ZoneOffset.UTC);
    }

    private LocalDateTime parseVietnamLocalToUtc(String value) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException("missing time");
        return LocalDateTime.parse(value.trim())
                .atZone(VIETNAM_ZONE)
                .withZoneSameInstant(ZoneOffset.UTC)
                .toLocalDateTime();
    }

    private String normalizeApplyMode(String value) {
        if (value == null) return "NEXT_ROUND";
        String mode = value.trim().toUpperCase(Locale.ROOT);
        return "SCHEDULED_TIME".equals(mode) ? mode : "NEXT_ROUND";
    }

    private void validateJson(List<String> errors, String json, String field, List<String> requiredKeys) {
        if (json == null || json.trim().isBlank()) {
            errors.add(field + " đang trống.");
            return;
        }
        try {
            Object parsed = mapper.readValue(json, Object.class);
            if (!(parsed instanceof Map<?, ?> map)) {
                errors.add(field + " phải là một đối tượng JSON.");
                return;
            }
            for (String key : requiredKeys) {
                if (!map.containsKey(key)) errors.add(field + " thiếu trường bắt buộc '" + key + "'.");
            }
        } catch (Exception ex) {
            errors.add(field + " có JSON sai cú pháp: " + ex.getMessage());
        }
    }

    private String gameCode(Long gameId) {
        if (gameId == null) return null;
        List<String> rows = jdbc.query(
                "SELECT code FROM game.games WHERE id=?",
                (rs, rowNum) -> rs.getString(1),
                gameId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> parseJsonObject(String json) {
        try {
            Object parsed = mapper.readValue(json, Object.class);
            if (parsed instanceof Map<?, ?> raw) {
                Map<String, Object> out = new LinkedHashMap<>();
                for (Map.Entry<?, ?> entry : raw.entrySet()) {
                    if (entry.getKey() != null) out.put(String.valueOf(entry.getKey()), entry.getValue());
                }
                return out;
            }
        } catch (Exception ignored) {
            // validateJson đã tạo thông báo cú pháp cụ thể.
        }
        return null;
    }

    public String normalizeJson(String json) {
        try {
            Object obj = mapper.readValue(json, Object.class);
            return mapper.writerWithDefaultPrettyPrinter().writeValueAsString(obj);
        } catch (Exception ex) {
            return json;
        }
    }

    private String uniqueOddsCode(String base) {
        String candidate = base.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9_]", "_");
        if (candidate.length() > 42) candidate = candidate.substring(0, 42);
        for (int i = 1; i < 1000; i++) {
            String code = candidate + i;
            Integer exists = jdbc.queryForObject("SELECT COUNT(1) FROM game.odds_profiles WHERE code=?", Integer.class, code);
            if (exists == null || exists == 0) return code;
        }
        return candidate + System.currentTimeMillis();
    }

    private void audit(String action, Long targetId, String reason) {
        try {
            jdbc.update("""
                INSERT INTO admin.admin_actions(action_type,target_type,target_id,reason,created_at)
                VALUES(?,N'game.game_rule_bindings',?,?,SYSUTCDATETIME())
            """, action, targetId == null ? 0L : targetId, reason);
        } catch (Exception ignored) {
            // Audit table có thể chưa có ở bản DB cũ; workflow chính vẫn phải hoạt động.
        }
    }

    private int count(String sql) {
        Integer value = jdbc.queryForObject(sql, Integer.class);
        return value == null ? 0 : value;
    }

    private Number num(Object value) {
        return (Number) value;
    }

    private int intValue(Object value) {
        return value instanceof Number n ? n.intValue() : 0;
    }

    private boolean bool(Object value) {
        if (value instanceof Boolean b) return b;
        if (value instanceof Number n) return n.intValue() != 0;
        return value != null && Boolean.parseBoolean(String.valueOf(value));
    }

    private void normalizeDateTime(Map<String, Object> row, String key) {
        Object value = row.get(key);
        if (value instanceof Timestamp timestamp) {
            row.put(key, timestamp.toLocalDateTime());
        }
    }

    public static class ValidationException extends RuntimeException {
        private final List<String> errors;

        public ValidationException(List<String> errors) {
            super(String.join("\n", errors));
            this.errors = errors;
        }

        public List<String> getErrors() {
            return errors;
        }
    }
}
