package sopvn.demo.gamedt.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import sopvn.demo.game.dto.GameRuleOddsConfig;
import sopvn.demo.game.repository.GameRuleConfigRepository;
import sopvn.demo.game.service.GameConfigActivationService;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class MiniGameRuleConfigService {
    private final GameRuleConfigRepository repository;
    private final GameConfigActivationService activationService;
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper = new ObjectMapper();

    public MiniGameRuleConfigService(GameRuleConfigRepository repository,
                                     GameConfigActivationService activationService,
                                     JdbcTemplate jdbc) {
        this.repository = repository;
        this.activationService = activationService;
        this.jdbc = jdbc;
    }

    public MiniRuleConfig loadForNewRound(String gameCode) {
        activationService.activateDueForNextRound(gameCode, null);
        return load(gameCode);
    }

    public MiniRuleConfig load(String gameCode) {
        GameRuleOddsConfig cfg = repository.findForRoom(gameCode, null);
        Map<String, Object> rule = parse(cfg == null ? null : cfg.ruleConfigJson());
        Map<String, Object> odds = parse(cfg == null ? null : cfg.oddsParamsJson());
        Map<String, Object> payload = cfg == null ? Map.of() : cfg.toPayload(rule, odds);
        return new MiniRuleConfig(rule, odds, payload, cfg);
    }

    /** Ghi dấu vết cấu hình vào round History sau khi repository riêng đã tạo round. */
    public void snapshotRound(Long roundId, MiniRuleConfig config) {
        if (roundId == null || roundId <= 0 || config == null || config.source() == null) return;
        GameRuleOddsConfig source = config.source();
        jdbc.update("""
                UPDATE [CasinoSimPlatform_History].[game].[game_rounds]
                SET binding_id=?, ruleset_id=?, odds_profile_id=?,
                    rule_snapshot_json=?, odds_snapshot_json=?, config_applied_at=SYSUTCDATETIME()
                WHERE id=?
                """,
                source.bindingId(), source.ruleSetId(), source.oddsProfileId(),
                source.ruleConfigJson(), source.oddsParamsJson(), roundId);
    }

    private Map<String, Object> parse(String json) {
        if (json == null || json.isBlank()) return Map.of();
        try {
            Map<String, Object> m = mapper.readValue(json, new TypeReference<Map<String, Object>>() {});
            return m == null ? Map.of() : m;
        } catch (Exception ex) {
            return Map.of();
        }
    }

    public static class MiniRuleConfig {
        private final Map<String, Object> rule;
        private final Map<String, Object> odds;
        private final Map<String, Object> payload;
        private final GameRuleOddsConfig source;

        MiniRuleConfig(Map<String, Object> rule,
                       Map<String, Object> odds,
                       Map<String, Object> payload,
                       GameRuleOddsConfig source) {
            this.rule = rule == null ? Map.of() : rule;
            this.odds = odds == null ? Map.of() : odds;
            this.payload = payload == null ? Map.of() : payload;
            this.source = source;
        }

        public Map<String, Object> payload() { return payload; }
        public GameRuleOddsConfig source() { return source; }
        public Map<String, Object> rule() { return rule; }
        public Map<String, Object> odds() { return odds; }

        public int intRule(String key, int def) { return intValue(rule.get(key), def); }
        public long longRule(String key, long def) { return longValue(rule.get(key), def); }
        public double doubleRule(String key, double def) { return doubleValue(rule.get(key), def); }
        public String stringRule(String key, String def) { return stringValue(rule.get(key), def); }
        public int intOdds(String key, int def) { return intValue(odds.get(key), def); }
        public long longOdds(String key, long def) { return longValue(odds.get(key), def); }
        public double doubleOdds(String key, double def) { return doubleValue(odds.get(key), def); }
        public String stringOdds(String key, String def) { return stringValue(odds.get(key), def); }

        public Map<String, Object> mapRule(String key) { return mapValue(rule.get(key)); }
        public Map<String, Object> mapOdds(String key) { return mapValue(odds.get(key)); }

        public List<Integer> intListRule(String key, List<Integer> def) {
            Object v = rule.get(key);
            List<Integer> out = intList(v);
            return out.isEmpty() ? def : out;
        }

        public List<Double> doubleListOdds(String key, List<Double> def) {
            Object v = odds.get(key);
            List<Double> out = doubleList(v);
            return out.isEmpty() ? def : out;
        }

        public List<Double> multiplierList(int rows, String risk) {
            Map<String, Object> tables = mapOdds("multipliers");
            Object byRows = tables.get(String.valueOf(rows));
            Map<String, Object> rowMap = mapValue(byRows);
            Object arr = rowMap.get(risk == null ? "" : risk.trim().toUpperCase(Locale.ROOT));
            return doubleList(arr);
        }

        public List<Double> anchorList(String risk) {
            Map<String, Object> anchors = mapOdds("defaultAnchors");
            Object arr = anchors.get(risk == null ? "" : risk.trim().toUpperCase(Locale.ROOT));
            return doubleList(arr);
        }

        public BigDecimal decimalOdds(String key, BigDecimal def) {
            BigDecimal v = decimalValue(odds.get(key));
            return v == null ? def : v;
        }

        public BigDecimal decimalRule(String key, BigDecimal def) {
            BigDecimal v = decimalValue(rule.get(key));
            return v == null ? def : v;
        }

        @SuppressWarnings("unchecked")
        public static Map<String, Object> mapValue(Object v) {
            if (v instanceof Map<?, ?> raw) {
                Map<String, Object> out = new LinkedHashMap<>();
                for (Map.Entry<?, ?> e : raw.entrySet()) {
                    if (e.getKey() != null) out.put(String.valueOf(e.getKey()), e.getValue());
                }
                return out;
            }
            return Map.of();
        }

        public static List<Integer> intList(Object v) {
            List<Integer> out = new ArrayList<>();
            if (v instanceof Iterable<?> it) {
                for (Object item : it) out.add(intValue(item, 0));
            }
            return out;
        }

        public static List<Double> doubleList(Object v) {
            List<Double> out = new ArrayList<>();
            if (v instanceof Iterable<?> it) {
                for (Object item : it) out.add(round2(doubleValue(item, 0.0)));
            }
            return out;
        }

        public static int intValue(Object v, int def) {
            if (v instanceof Number n) return n.intValue();
            if (v != null) {
                try { return Integer.parseInt(String.valueOf(v).trim()); } catch (Exception ignored) {}
            }
            return def;
        }

        public static long longValue(Object v, long def) {
            if (v instanceof Number n) return n.longValue();
            if (v != null) {
                try { return Long.parseLong(String.valueOf(v).trim()); } catch (Exception ignored) {}
            }
            return def;
        }

        public static double doubleValue(Object v, double def) {
            if (v instanceof Number n) return n.doubleValue();
            if (v != null) {
                try { return Double.parseDouble(String.valueOf(v).trim()); } catch (Exception ignored) {}
            }
            return def;
        }

        public static BigDecimal decimalValue(Object v) {
            if (v instanceof BigDecimal bd) return bd;
            if (v instanceof Number n) return BigDecimal.valueOf(n.doubleValue());
            if (v != null) {
                try { return new BigDecimal(String.valueOf(v).trim()); } catch (Exception ignored) {}
            }
            return null;
        }

        public static String stringValue(Object v, String def) {
            if (v == null) return def;
            String s = String.valueOf(v);
            return s.isBlank() ? def : s;
        }

        public static double round2(double value) {
            return BigDecimal.valueOf(value).setScale(2, java.math.RoundingMode.HALF_UP).doubleValue();
        }
    }
}
