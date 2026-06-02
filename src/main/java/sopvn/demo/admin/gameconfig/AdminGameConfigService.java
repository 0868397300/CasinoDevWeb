package sopvn.demo.admin.gameconfig;

import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class AdminGameConfigService {
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;

    public AdminGameConfigService(JdbcTemplate jdbc, ObjectMapper mapper) {
        this.jdbc = jdbc;
        this.mapper = mapper;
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
        for (Map<String, Object> g : summaries) {
            if (bool(g.get("missing_rule"))) missingRule++;
            if (bool(g.get("missing_binding"))) missingBinding++;
            if (bool(g.get("missing_odds"))) missingOdds++;
            if (bool(g.get("inactive_config"))) inactive++;
        }

        m.put("ruleCount", count("SELECT COUNT(1) FROM game.game_rule_sets"));
        m.put("oddsCount", count("SELECT COUNT(1) FROM game.odds_profiles"));
        m.put("bindingCount", count("SELECT COUNT(1) FROM game.game_rule_bindings"));
        m.put("roomOverrideCount", count("SELECT COUNT(1) FROM game.game_rule_bindings WHERE room_id IS NOT NULL"));
        m.put("missingRuleCount", missingRule);
        m.put("missingBindingCount", missingBinding);
        m.put("missingOddsCount", missingOdds);
        m.put("inactiveBindingCount", inactive);
        m.put("needsCheckCount", missingRule + missingBinding + missingOdds + inactive);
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
            int bindingCount = count("SELECT COUNT(1) FROM game.game_rule_bindings WHERE game_id=" + gameId);
            int overrideCount = count("SELECT COUNT(1) FROM game.game_rule_bindings WHERE game_id=" + gameId + " AND room_id IS NOT NULL");
            int validOverrideCount = count("""
                SELECT COUNT(DISTINCT b.room_id)
                FROM game.game_rule_bindings b
                JOIN game.game_rule_sets rs ON rs.id = b.ruleset_id AND rs.is_active = 1
                JOIN game.odds_profiles op ON op.id = b.odds_profile_id AND op.is_active = 1
                JOIN game.game_rooms r ON r.id = b.room_id AND r.game_id = b.game_id
                WHERE b.game_id = """ + gameId + " AND b.room_id IS NOT NULL");
            int defaultValid = count("""
                SELECT COUNT(1)
                FROM game.game_rule_bindings b
                JOIN game.game_rule_sets rs ON rs.id = b.ruleset_id AND rs.is_active = 1
                JOIN game.odds_profiles op ON op.id = b.odds_profile_id AND op.is_active = 1
                WHERE b.game_id = """ + gameId + " AND b.room_id IS NULL");
            int inactiveCount = count("""
                SELECT COUNT(1)
                FROM game.game_rule_bindings b
                LEFT JOIN game.game_rule_sets rs ON rs.id = b.ruleset_id
                LEFT JOIN game.odds_profiles op ON op.id = b.odds_profile_id
                WHERE b.game_id = """ + gameId + " AND (ISNULL(rs.is_active,0)=0 OR (b.odds_profile_id IS NOT NULL AND ISNULL(op.is_active,0)=0))");
            int bindingMissingOddsRaw = count("SELECT COUNT(1) FROM game.game_rule_bindings WHERE game_id=" + gameId + " AND odds_profile_id IS NULL");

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
        return rows;
    }

    public List<Map<String, Object>> ruleSets(Long gameId) {
        List<Object> args = new ArrayList<>();
        String where = "";
        if (gameId != null) { where = " WHERE rs.game_id = ? "; args.add(gameId); }
        return jdbc.queryForList("""
            SELECT rs.id, rs.game_id, g.code AS game_code, g.name AS game_name,
                   rs.version, rs.config_json, rs.is_active, rs.created_at,
                   JSON_VALUE(rs.config_json, '$.engine') AS engine,
                   (SELECT COUNT(1) FROM game.game_rule_bindings b WHERE b.ruleset_id = rs.id) AS used_count
            FROM game.game_rule_sets rs
            JOIN game.games g ON g.id = rs.game_id
        """ + where + " ORDER BY g.code, rs.version DESC", args.toArray());
    }

    public Map<String, Object> ruleSet(Long id) {
        return jdbc.queryForMap("""
            SELECT rs.id, rs.game_id, g.code AS game_code, g.name AS game_name,
                   rs.version, rs.config_json, rs.is_active, rs.created_at,
                   JSON_VALUE(rs.config_json, '$.engine') AS engine,
                   (SELECT COUNT(1) FROM game.game_rule_bindings b WHERE b.ruleset_id = rs.id) AS used_count
            FROM game.game_rule_sets rs
            JOIN game.games g ON g.id = rs.game_id
            WHERE rs.id = ?
        """, id);
    }

    public List<Map<String, Object>> oddsProfiles() {
        return jdbc.queryForList("""
            SELECT op.id, op.code, op.name, op.params_json, op.is_active, op.created_at,
                   JSON_VALUE(op.params_json, '$.profileType') AS profile_type,
                   (SELECT COUNT(1) FROM game.game_rule_bindings b WHERE b.odds_profile_id = op.id) AS used_count
            FROM game.odds_profiles op
            ORDER BY op.code
        """);
    }

    public Map<String, Object> oddsProfile(Long id) {
        return jdbc.queryForMap("""
            SELECT op.id, op.code, op.name, op.params_json, op.is_active, op.created_at,
                   JSON_VALUE(op.params_json, '$.profileType') AS profile_type,
                   (SELECT COUNT(1) FROM game.game_rule_bindings b WHERE b.odds_profile_id = op.id) AS used_count
            FROM game.odds_profiles op
            WHERE op.id = ?
        """, id);
    }

    public List<Map<String, Object>> roomsByGame(Long gameId) {
        if (gameId == null) return List.of();
        return jdbc.queryForList("""
            SELECT r.id, r.room_code, r.name, r.status, r.min_bet, r.max_bet, r.max_players,
                   frc.scene_code, frc.scene_name
            FROM game.game_rooms r
            LEFT JOIN game.fish_room_configs frc ON frc.room_id = r.id
            WHERE r.game_id = ?
            ORDER BY r.room_code
        """, gameId);
    }

    public List<Map<String, Object>> bindings(Long gameId) {
        List<Object> args = new ArrayList<>();
        String where = "";
        if (gameId != null) { where = " WHERE b.game_id = ? "; args.add(gameId); }
        List<Map<String, Object>> raw = jdbc.queryForList("""
            SELECT b.id, b.game_id, g.code AS game_code, g.name AS game_name,
                   b.room_id, r.room_code, r.name AS room_name, r.status AS room_status,
                   b.ruleset_id, rs.version AS ruleset_version, rs.is_active AS ruleset_active,
                   b.odds_profile_id, op.code AS odds_code, op.name AS odds_name, op.is_active AS odds_active,
                   b.created_at,
                   CASE WHEN b.room_id IS NULL THEN 'DEFAULT' ELSE 'ROOM_OVERRIDE' END AS binding_scope
            FROM game.game_rule_bindings b
            JOIN game.games g ON g.id = b.game_id
            LEFT JOIN game.game_rooms r ON r.id = b.room_id
            LEFT JOIN game.game_rule_sets rs ON rs.id = b.ruleset_id
            LEFT JOIN game.odds_profiles op ON op.id = b.odds_profile_id
        """ + where + " ORDER BY g.code, CASE WHEN b.room_id IS NULL THEN 0 ELSE 1 END, r.room_code", args.toArray());

        boolean defaultNotRequired = false;
        if (gameId != null) defaultNotRequired = allRoomsHaveValidOverride(gameId);
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map<String, Object> b : raw) {
            Map<String, Object> row = new LinkedHashMap<>(b);
            row.put("default_not_required", defaultNotRequired && row.get("room_id") == null);
            rows.add(row);
        }
        return rows;
    }

    private boolean allRoomsHaveValidOverride(Long gameId) {
        int roomCount = count("SELECT COUNT(1) FROM game.game_rooms WHERE game_id=" + gameId);
        if (roomCount <= 0) return false;
        int validOverrideCount = count("""
            SELECT COUNT(DISTINCT b.room_id)
            FROM game.game_rule_bindings b
            JOIN game.game_rule_sets rs ON rs.id = b.ruleset_id AND rs.is_active = 1
            JOIN game.odds_profiles op ON op.id = b.odds_profile_id AND op.is_active = 1
            JOIN game.game_rooms r ON r.id = b.room_id AND r.game_id = b.game_id
            WHERE b.game_id = """ + gameId + " AND b.room_id IS NOT NULL");
        return validOverrideCount >= roomCount;
    }

    public List<Map<String, Object>> activeRuleSetsByGame(Long gameId) {
        if (gameId == null) return List.of();
        return jdbc.queryForList("""
            SELECT id, version, config_json, JSON_VALUE(config_json, '$.engine') AS engine, is_active
            FROM game.game_rule_sets
            WHERE game_id = ? AND is_active = 1
            ORDER BY version DESC
        """, gameId);
    }

    public List<Map<String, Object>> activeOddsProfiles() {
        return jdbc.queryForList("""
            SELECT id, code, name, params_json, JSON_VALUE(params_json, '$.profileType') AS profile_type, is_active
            FROM game.odds_profiles
            WHERE is_active = 1
            ORDER BY code
        """);
    }

    @Transactional
    public Long saveRuleSet(Long id, Long gameId, Integer version, String configJson, boolean active, boolean allowDirectEdit) {
        List<String> errors = validateRuleSet(id, gameId, version, configJson, allowDirectEdit);
        if (!errors.isEmpty()) throw new ValidationException(errors);
        String normalized = normalizeJson(configJson);
        if (id == null) {
            jdbc.update("""
                INSERT INTO game.game_rule_sets(game_id, version, config_json, is_active, created_at)
                VALUES(?, ?, ?, ?, SYSUTCDATETIME())
            """, gameId, version, normalized, active ? 1 : 0);
            return jdbc.queryForObject("SELECT MAX(id) FROM game.game_rule_sets WHERE game_id=? AND version=?", Long.class, gameId, version);
        }
        jdbc.update("UPDATE game.game_rule_sets SET game_id=?, version=?, config_json=?, is_active=? WHERE id=?",
                gameId, version, normalized, active ? 1 : 0, id);
        return id;
    }

    @Transactional
    public Long cloneRuleSet(Long sourceId) {
        Map<String, Object> src = ruleSet(sourceId);
        Long gameId = num(src.get("game_id")).longValue();
        Integer nextVersion = jdbc.queryForObject("SELECT ISNULL(MAX(version),0)+1 FROM game.game_rule_sets WHERE game_id=?", Integer.class, gameId);
        String json = String.valueOf(src.get("config_json"));
        jdbc.update("""
            INSERT INTO game.game_rule_sets(game_id, version, config_json, is_active, created_at)
            VALUES(?, ?, ?, 0, SYSUTCDATETIME())
        """, gameId, nextVersion, json);
        return jdbc.queryForObject("SELECT MAX(id) FROM game.game_rule_sets WHERE game_id=? AND version=?", Long.class, gameId, nextVersion);
    }

    @Transactional
    public void toggleRuleSet(Long id, boolean active) {
        jdbc.update("UPDATE game.game_rule_sets SET is_active=? WHERE id=?", active ? 1 : 0, id);
    }

    @Transactional
    public Long saveOddsProfile(Long id, String code, String name, String paramsJson, boolean active, boolean allowDirectEdit) {
        List<String> errors = validateOddsProfile(id, code, name, paramsJson, allowDirectEdit);
        if (!errors.isEmpty()) throw new ValidationException(errors);
        String normalized = normalizeJson(paramsJson);
        if (id == null) {
            jdbc.update("""
                INSERT INTO game.odds_profiles(code, name, params_json, is_active, created_at)
                VALUES(?, ?, ?, ?, SYSUTCDATETIME())
            """, code.trim().toUpperCase(Locale.ROOT), name.trim(), normalized, active ? 1 : 0);
            return jdbc.queryForObject("SELECT MAX(id) FROM game.odds_profiles WHERE code=?", Long.class, code.trim().toUpperCase(Locale.ROOT));
        }
        jdbc.update("UPDATE game.odds_profiles SET code=?, name=?, params_json=?, is_active=? WHERE id=?",
                code.trim().toUpperCase(Locale.ROOT), name.trim(), normalized, active ? 1 : 0, id);
        return id;
    }

    @Transactional
    public Long cloneOddsProfile(Long sourceId) {
        Map<String, Object> src = oddsProfile(sourceId);
        String base = String.valueOf(src.get("code"));
        String code = uniqueOddsCode(base + "_COPY");
        jdbc.update("""
            INSERT INTO game.odds_profiles(code, name, params_json, is_active, created_at)
            VALUES(?, ?, ?, 0, SYSUTCDATETIME())
        """, code, String.valueOf(src.get("name")) + " - Bản nháp", String.valueOf(src.get("params_json")));
        return jdbc.queryForObject("SELECT MAX(id) FROM game.odds_profiles WHERE code=?", Long.class, code);
    }

    @Transactional
    public void toggleOddsProfile(Long id, boolean active) {
        jdbc.update("UPDATE game.odds_profiles SET is_active=? WHERE id=?", active ? 1 : 0, id);
    }

    @Transactional
    public void saveBinding(Long gameId, Long roomId, Long ruleSetId, Long oddsProfileId, String applyMode, String reason) {
        List<String> errors = validateBinding(gameId, roomId, ruleSetId, oddsProfileId, applyMode, reason);
        if (!errors.isEmpty()) throw new ValidationException(errors);
        Long existing = findBindingId(gameId, roomId);
        if (existing == null) {
            jdbc.update("""
                INSERT INTO game.game_rule_bindings(game_id, room_id, ruleset_id, odds_profile_id, created_at)
                VALUES(?, ?, ?, ?, SYSUTCDATETIME())
            """, gameId, roomId, ruleSetId, oddsProfileId);
        } else {
            jdbc.update("UPDATE game.game_rule_bindings SET ruleset_id=?, odds_profile_id=? WHERE id=?", ruleSetId, oddsProfileId, existing);
        }
        try {
            jdbc.update("""
                INSERT INTO admin.admin_actions(action_type, target_type, target_id, reason, created_at)
                VALUES(N'GAME_CONFIG_BINDING_UPDATE', N'game.game_rule_bindings', ?, ?, SYSUTCDATETIME())
            """, existing == null ? 0L : existing, "mode=" + applyMode + "; " + reason);
        } catch (Exception ignored) { }
    }

    public List<String> validateRuleSet(Long id, Long gameId, Integer version, String json, boolean allowDirectEdit) {
        List<String> e = new ArrayList<>();
        if (gameId == null) e.add("Bạn chưa chọn game. Hãy chọn game mà bộ luật này áp dụng, ví dụ TAIXIU_01 hoặc BACCARAT_01.");
        if (version == null || version <= 0) e.add("Version phải là số nguyên lớn hơn 0. Gợi ý: dùng version tiếp theo như 2, 3, 4.");
        validateJson(e, json, "config_json", List.of("engine"));
        if (gameId != null && version != null) {
            Integer dup = jdbc.queryForObject("SELECT COUNT(1) FROM game.game_rule_sets WHERE game_id=? AND version=? AND (? IS NULL OR id<>?)", Integer.class, gameId, version, id, id);
            if (dup != null && dup > 0) e.add("Game này đã có ruleset version " + version + ". Hãy tăng version hoặc sửa bản nháp khác.");
        }
        if (id != null && !allowDirectEdit) {
            int used = count("SELECT COUNT(1) FROM game.game_rule_bindings WHERE ruleset_id=" + id);
            if (used > 0) e.add("Ruleset này đang được " + used + " game/phòng sử dụng. Không nên sửa trực tiếp. Hãy bấm 'Nhân bản' để tạo version mới rồi gán lại.");
        }
        return e;
    }

    public List<String> validateOddsProfile(Long id, String code, String name, String json, boolean allowDirectEdit) {
        List<String> e = new ArrayList<>();
        if (code == null || code.trim().isBlank()) e.add("Bạn chưa nhập code odds profile. Gợi ý: TAIXIU_STD_190_V2 hoặc BACCARAT_T02_SPEED_V2.");
        else if (!code.trim().matches("[A-Za-z0-9_]{3,50}")) e.add("Code chỉ nên gồm chữ in hoa, số và dấu gạch dưới, độ dài 3-50 ký tự. Ví dụ: TAIXIU_LOW_180.");
        if (name == null || name.trim().isBlank()) e.add("Bạn chưa nhập tên hiển thị. Gợi ý: Tài Xỉu odds thấp x1.80.");
        validateJson(e, json, "params_json", List.of());
        if (code != null && !code.trim().isBlank()) {
            Integer dup = jdbc.queryForObject("SELECT COUNT(1) FROM game.odds_profiles WHERE code=? AND (? IS NULL OR id<>?)", Integer.class, code.trim().toUpperCase(Locale.ROOT), id, id);
            if (dup != null && dup > 0) e.add("Code odds profile này đã tồn tại. Hãy đổi code, ví dụ thêm _V2 hoặc _COPY.");
        }
        if (id != null && !allowDirectEdit) {
            int used = count("SELECT COUNT(1) FROM game.game_rule_bindings WHERE odds_profile_id=" + id);
            if (used > 0) e.add("Odds profile này đang được " + used + " game/phòng sử dụng. Không nên sửa trực tiếp. Hãy bấm 'Nhân bản' để tạo profile mới rồi gán lại.");
        }
        return e;
    }

    public List<String> validateBinding(Long gameId, Long roomId, Long ruleSetId, Long oddsProfileId, String applyMode, String reason) {
        List<String> e = new ArrayList<>();
        if (gameId == null) e.add("Bạn chưa chọn game. Hãy chọn game trước khi gán cấu hình.");
        if (ruleSetId == null) e.add("Bạn chưa chọn bộ luật. Mỗi binding bắt buộc phải có ruleset_id.");
        if (oddsProfileId == null) e.add("Bạn chưa chọn odds profile. Nếu để trống, client/backend có thể phải fallback về config_json và khó kiểm soát tỉ lệ.");
        if (applyMode == null || applyMode.isBlank()) e.add("Bạn chưa chọn thời điểm áp dụng. Gợi ý an toàn: Áp dụng từ ván tiếp theo.");
        if (reason == null || reason.trim().length() < 5) e.add("Vui lòng nhập lý do thay đổi ít nhất 5 ký tự để audit sau này dễ đối soát.");
        if (gameId != null && roomId != null) {
            int ok = count("SELECT COUNT(1) FROM game.game_rooms WHERE id=" + roomId + " AND game_id=" + gameId);
            if (ok == 0) e.add("Phòng được chọn không thuộc game hiện tại. Hãy chọn lại đúng phòng của game.");
        }
        if (gameId != null && ruleSetId != null) {
            int ok = count("SELECT COUNT(1) FROM game.game_rule_sets WHERE id=" + ruleSetId + " AND game_id=" + gameId + " AND is_active=1");
            if (ok == 0) e.add("Ruleset được chọn không thuộc game hiện tại hoặc đang inactive. Hãy chọn ruleset active của đúng game.");
        }
        if (oddsProfileId != null) {
            int ok = count("SELECT COUNT(1) FROM game.odds_profiles WHERE id=" + oddsProfileId + " AND is_active=1");
            if (ok == 0) e.add("Odds profile được chọn đang inactive hoặc không tồn tại. Hãy kích hoạt odds profile trước khi gán.");
        }
        return e;
    }

    private void validateJson(List<String> errors, String json, String field, List<String> requiredKeys) {
        if (json == null || json.trim().isBlank()) {
            errors.add(field + " đang trống. Hãy nhập bằng form cấu hình hoặc dùng JSON hợp lệ, ví dụ {\"engine\":\"TAIXIU_V1\"}.");
            return;
        }
        try {
            Object parsed = mapper.readValue(json, Object.class);
            if (!(parsed instanceof Map)) {
                errors.add(field + " phải là JSON object bắt đầu bằng { } chứ không phải mảng hoặc chuỗi.");
                return;
            }
            Map<?,?> map = (Map<?,?>) parsed;
            for (String k : requiredKeys) {
                if (!map.containsKey(k)) errors.add(field + " thiếu key bắt buộc '" + k + "'. Hãy nhập trường " + k + " ở form cấu hình hoặc tab JSON nâng cao.");
            }
        } catch (Exception ex) {
            errors.add(field + " sai cú pháp JSON: " + ex.getMessage() + ". Gợi ý: dùng form cấu hình bên trên để hệ thống tự chuyển sang JSON, hoặc kiểm tra dấu phẩy/dấu ngoặc kép.");
        }
    }

    public String normalizeJson(String json) {
        try {
            Object obj = mapper.readValue(json, Object.class);
            return mapper.writerWithDefaultPrettyPrinter().writeValueAsString(obj);
        } catch (Exception e) {
            return json;
        }
    }

    private Long findBindingId(Long gameId, Long roomId) {
        try {
            if (roomId == null) return jdbc.queryForObject("SELECT TOP 1 id FROM game.game_rule_bindings WHERE game_id=? AND room_id IS NULL", Long.class, gameId);
            return jdbc.queryForObject("SELECT TOP 1 id FROM game.game_rule_bindings WHERE game_id=? AND room_id=?", Long.class, gameId, roomId);
        } catch (EmptyResultDataAccessException ex) {
            return null;
        }
    }

    private String uniqueOddsCode(String base) {
        String candidate = base.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9_]", "_");
        if (candidate.length() > 44) candidate = candidate.substring(0, 44);
        for (int i = 1; i < 1000; i++) {
            String c = candidate + "_" + i;
            if (count("SELECT COUNT(1) FROM game.odds_profiles WHERE code=N'" + c.replace("'", "''") + "'") == 0) return c;
        }
        return candidate + "_COPY" + System.currentTimeMillis();
    }

    private int count(String sql) {
        Integer v = jdbc.queryForObject(sql, Integer.class);
        return v == null ? 0 : v;
    }

    private Number num(Object o) {
        return (Number) o;
    }

    private boolean bool(Object o) {
        return Boolean.TRUE.equals(o);
    }

    public static class ValidationException extends RuntimeException {
        private final List<String> errors;
        public ValidationException(List<String> errors) {
            super(String.join("\n", errors));
            this.errors = errors;
        }
        public List<String> getErrors() { return errors; }
    }
}
