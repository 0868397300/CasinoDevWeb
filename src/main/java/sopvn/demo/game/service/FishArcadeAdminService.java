package sopvn.demo.game.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class FishArcadeAdminService {

    private static final String GAME_CODE = "FISH_01";

    @PersistenceContext
    private EntityManager em;

    private final FishArcadeService fishArcadeService;

    public FishArcadeAdminService(FishArcadeService fishArcadeService) {
        this.fishArcadeService = fishArcadeService;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> overview() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("rooms", listRooms());
        out.put("events", listEvents());
        out.put("rewards", listRewards());
        out.put("items", listItems());
        return out;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listRooms() {
        return em.createNativeQuery(
                        "SELECT r.id, r.room_code, r.name, r.min_bet, r.max_bet, " +
                                "ISNULL(cfg.scene_code,N''), ISNULL(cfg.scene_name,N''), ISNULL(cfg.bet_step,1), ISNULL(cfg.min_cannon_level,1), ISNULL(cfg.max_cannon_level,10), " +
                                "ISNULL(cfg.speed_jackpot_unlock_bet,20), ISNULL(cfg.mega_jackpot_unlock_bet,60), ISNULL(cfg.lucky_jackpot_unlock_bet,100), CAST(0.05 AS decimal(10,4)), " +
                                "ISNULL(bp.profile_code,N'DEFAULT'), ISNULL(bp.profile_name,N'Mac dinh'), ISNULL(bp.target_count_min,18), ISNULL(bp.target_count_max,34), " +
                                "ISNULL(bp.common_weight_rate,1.0), ISNULL(bp.gold_weight_rate,1.0), ISNULL(bp.special_weight_rate,1.0), ISNULL(bp.boss_weight_rate,1.0), ISNULL(bp.jackpot_weight_rate,1.0), " +
                                "ISNULL(bp.common_hp_rate,1.0), ISNULL(bp.gold_hp_rate,1.0), ISNULL(bp.special_hp_rate,1.0), ISNULL(bp.boss_hp_rate,1.0), ISNULL(bp.jackpot_hp_rate,1.0), " +
                                "ISNULL(bp.common_kill_rate,1.0), ISNULL(bp.gold_kill_rate,1.0), ISNULL(bp.special_kill_rate,1.0), ISNULL(bp.boss_kill_rate,1.0), ISNULL(bp.jackpot_kill_rate,1.0), " +
                                "ISNULL(bp.boss_spawn_cap,2), ISNULL(bp.jackpot_spawn_cap,1) " +
                                "FROM game.game_rooms r " +
                                "JOIN game.games g ON g.id=r.game_id " +
                                "LEFT JOIN game.fish_room_configs cfg ON cfg.room_id=r.id " +
                                "LEFT JOIN game.fish_room_balance_profiles bp ON bp.room_id=r.id AND bp.is_active=1 " +
                                "WHERE g.code=? ORDER BY r.room_code")
                .setParameter(1, GAME_CODE)
                .getResultList()
                .stream().map(this::roomRow).toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listEvents() {
        return em.createNativeQuery(
                        "SELECT id, event_code, name, event_status, start_at, end_at, point_currency_code, description FROM game.fish_events ORDER BY id DESC")
                .getResultList().stream().map(this::eventRow).toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listRewards() {
        return em.createNativeQuery(
                        "SELECT r.id, e.event_code, r.event_id, r.reward_code, r.name, r.reward_type, r.point_cost, r.reward_value, r.item_code, r.stock_qty, r.per_user_limit, r.daily_user_limit, r.sort_order, r.is_active " +
                                "FROM game.fish_event_rewards r JOIN game.fish_events e ON e.id=r.event_id ORDER BY r.event_id DESC, r.sort_order ASC, r.id DESC")
                .getResultList().stream().map(this::rewardRow).toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listItems() {
        return em.createNativeQuery(
                        "SELECT id, item_code, item_name, item_type, rarity, stack_limit, icon_key, is_active FROM game.fish_item_catalog ORDER BY id DESC")
                .getResultList().stream().map(this::itemRow).toList();
    }

    @Transactional
    public Map<String, Object> saveRoom(Map<String, Object> body) {
        long roomId = num(body.get("roomId")).longValue();
        em.createNativeQuery(
                        "IF NOT EXISTS (SELECT 1 FROM game.fish_room_configs WHERE room_id=?) " +
                                "INSERT INTO game.fish_room_configs(room_id,scene_code,scene_name,bet_step,min_cannon_level,max_cannon_level,speed_jackpot_unlock_bet,mega_jackpot_unlock_bet,lucky_jackpot_unlock_bet,created_at,updated_at) " +
                                "VALUES (?,?,?, ?,?,?, ?,?,?, SYSUTCDATETIME(),SYSUTCDATETIME())")
                .setParameter(1, roomId)
                .setParameter(2, roomId)
                .setParameter(3, str(body.get("sceneCode"), "SCENE"))
                .setParameter(4, str(body.get("sceneName"), "Fish Room"))
                .setParameter(5, num(body.get("betStep")))
                .setParameter(6, num(body.get("minCannonLevel")))
                .setParameter(7, num(body.get("maxCannonLevel")))
                .setParameter(8, num(body.get("speedUnlock")))
                .setParameter(9, num(body.get("megaUnlock")))
                .setParameter(10, num(body.get("luckyUnlock")))
                .executeUpdate();
        em.createNativeQuery(
                        "UPDATE game.fish_room_configs SET scene_code=?, scene_name=?, bet_step=?, min_cannon_level=?, max_cannon_level=?, speed_jackpot_unlock_bet=?, mega_jackpot_unlock_bet=?, lucky_jackpot_unlock_bet=?, updated_at=SYSUTCDATETIME() WHERE room_id=?")
                .setParameter(1, str(body.get("sceneCode"), "SCENE"))
                .setParameter(2, str(body.get("sceneName"), "Fish Room"))
                .setParameter(3, num(body.get("betStep")))
                .setParameter(4, num(body.get("minCannonLevel")))
                .setParameter(5, num(body.get("maxCannonLevel")))
                .setParameter(6, num(body.get("speedUnlock")))
                .setParameter(7, num(body.get("megaUnlock")))
                .setParameter(8, num(body.get("luckyUnlock")))
                .setParameter(9, roomId)
                .executeUpdate();

        em.createNativeQuery(
                        "IF NOT EXISTS (SELECT 1 FROM game.fish_room_balance_profiles WHERE room_id=?) " +
                                "INSERT INTO game.fish_room_balance_profiles(room_id,profile_code,profile_name,target_count_min,target_count_max,common_weight_rate,gold_weight_rate,special_weight_rate,boss_weight_rate,jackpot_weight_rate,common_hp_rate,gold_hp_rate,special_hp_rate,boss_hp_rate,jackpot_hp_rate,common_kill_rate,gold_kill_rate,special_kill_rate,boss_kill_rate,jackpot_kill_rate,boss_spawn_cap,jackpot_spawn_cap,is_active,created_at,updated_at) " +
                                "VALUES (?,?,?, ?,?, ?,?,?,?, ?, ?,?,?,?, ?, ?,?,?,?, ?, ?,?, 1, SYSUTCDATETIME(),SYSUTCDATETIME())")
                .setParameter(1, roomId)
                .setParameter(2, roomId)
                .setParameter(3, str(body.get("profileCode"), "DEFAULT"))
                .setParameter(4, str(body.get("profileName"), "Mac dinh"))
                .setParameter(5, num(body.get("targetCountMin")))
                .setParameter(6, num(body.get("targetCountMax")))
                .setParameter(7, dec(body.get("commonWeightRate")))
                .setParameter(8, dec(body.get("goldWeightRate")))
                .setParameter(9, dec(body.get("specialWeightRate")))
                .setParameter(10, dec(body.get("bossWeightRate")))
                .setParameter(11, dec(body.get("jackpotWeightRate")))
                .setParameter(12, dec(body.get("commonHpRate")))
                .setParameter(13, dec(body.get("goldHpRate")))
                .setParameter(14, dec(body.get("specialHpRate")))
                .setParameter(15, dec(body.get("bossHpRate")))
                .setParameter(16, dec(body.get("jackpotHpRate")))
                .setParameter(17, dec(body.get("commonKillRate")))
                .setParameter(18, dec(body.get("goldKillRate")))
                .setParameter(19, dec(body.get("specialKillRate")))
                .setParameter(20, dec(body.get("bossKillRate")))
                .setParameter(21, dec(body.get("jackpotKillRate")))
                .setParameter(22, num(body.get("bossSpawnCap")))
                .setParameter(23, num(body.get("jackpotSpawnCap")))
                .executeUpdate();
        em.createNativeQuery(
                        "UPDATE game.fish_room_balance_profiles SET profile_code=?, profile_name=?, target_count_min=?, target_count_max=?, common_weight_rate=?, gold_weight_rate=?, special_weight_rate=?, boss_weight_rate=?, jackpot_weight_rate=?, common_hp_rate=?, gold_hp_rate=?, special_hp_rate=?, boss_hp_rate=?, jackpot_hp_rate=?, common_kill_rate=?, gold_kill_rate=?, special_kill_rate=?, boss_kill_rate=?, jackpot_kill_rate=?, boss_spawn_cap=?, jackpot_spawn_cap=?, updated_at=SYSUTCDATETIME() WHERE room_id=?")
                .setParameter(1, str(body.get("profileCode"), "DEFAULT"))
                .setParameter(2, str(body.get("profileName"), "Mac dinh"))
                .setParameter(3, num(body.get("targetCountMin")))
                .setParameter(4, num(body.get("targetCountMax")))
                .setParameter(5, dec(body.get("commonWeightRate")))
                .setParameter(6, dec(body.get("goldWeightRate")))
                .setParameter(7, dec(body.get("specialWeightRate")))
                .setParameter(8, dec(body.get("bossWeightRate")))
                .setParameter(9, dec(body.get("jackpotWeightRate")))
                .setParameter(10, dec(body.get("commonHpRate")))
                .setParameter(11, dec(body.get("goldHpRate")))
                .setParameter(12, dec(body.get("specialHpRate")))
                .setParameter(13, dec(body.get("bossHpRate")))
                .setParameter(14, dec(body.get("jackpotHpRate")))
                .setParameter(15, dec(body.get("commonKillRate")))
                .setParameter(16, dec(body.get("goldKillRate")))
                .setParameter(17, dec(body.get("specialKillRate")))
                .setParameter(18, dec(body.get("bossKillRate")))
                .setParameter(19, dec(body.get("jackpotKillRate")))
                .setParameter(20, num(body.get("bossSpawnCap")))
                .setParameter(21, num(body.get("jackpotSpawnCap")))
                .setParameter(22, roomId)
                .executeUpdate();

        fishArcadeService.reloadAdminConfig();
        return Map.of("ok", true, "message", "Room configuration and balance profile saved");
    }

    @Transactional
    public Map<String, Object> saveEvent(Map<String, Object> body) {
        Number id = numOrNull(body.get("id"));
        if (id == null || id.longValue() <= 0) {
            em.createNativeQuery(
                            "INSERT INTO game.fish_events(game_id,event_code,name,event_status,start_at,end_at,point_currency_code,description,created_at,updated_at) VALUES ((SELECT id FROM game.games WHERE code=?),?,?,?,?,?,?,?,SYSUTCDATETIME(),SYSUTCDATETIME())")
                    .setParameter(1, GAME_CODE)
                    .setParameter(2, str(body.get("eventCode"), "FISH_EVENT" + System.currentTimeMillis()))
                    .setParameter(3, str(body.get("name"), "Su kien moi"))
                    .setParameter(4, str(body.get("eventStatus"), "DRAFT"))
                    .setParameter(5, ts(body.get("startAt")))
                    .setParameter(6, ts(body.get("endAt")))
                    .setParameter(7, str(body.get("pointCurrencyCode"), "POINT"))
                    .setParameter(8, str(body.get("description"), ""))
                    .executeUpdate();
        } else {
            em.createNativeQuery(
                            "UPDATE game.fish_events SET event_code=?, name=?, event_status=?, start_at=?, end_at=?, point_currency_code=?, description=?, updated_at=SYSUTCDATETIME() WHERE id=?")
                    .setParameter(1, str(body.get("eventCode"), "FISH_EVENT" + id.longValue()))
                    .setParameter(2, str(body.get("name"), "Su kien"))
                    .setParameter(3, str(body.get("eventStatus"), "DRAFT"))
                    .setParameter(4, ts(body.get("startAt")))
                    .setParameter(5, ts(body.get("endAt")))
                    .setParameter(6, str(body.get("pointCurrencyCode"), "POINT"))
                    .setParameter(7, str(body.get("description"), ""))
                    .setParameter(8, id.longValue())
                    .executeUpdate();
        }
        return Map.of("ok", true, "message", "Event saved");
    }

    @Transactional
    public Map<String, Object> saveReward(Map<String, Object> body) {
        Number id = numOrNull(body.get("id"));
        long eventId = num(body.get("eventId")).longValue();
        if (id == null || id.longValue() <= 0) {
            em.createNativeQuery(
                            "INSERT INTO game.fish_event_rewards(event_id,reward_code,name,reward_type,point_cost,reward_value,item_code,stock_qty,per_user_limit,daily_user_limit,sort_order,is_active,created_at,updated_at) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,SYSUTCDATETIME(),SYSUTCDATETIME())")
                    .setParameter(1, eventId)
                    .setParameter(2, str(body.get("rewardCode"), "REWARD" + System.currentTimeMillis()))
                    .setParameter(3, str(body.get("name"), "Phan thuong"))
                    .setParameter(4, str(body.get("rewardType"), "CHIP"))
                    .setParameter(5, num(body.get("pointCost")))
                    .setParameter(6, numOrNull(body.get("rewardValue")))
                    .setParameter(7, nullableStr(body.get("itemCode")))
                    .setParameter(8, numOrNull(body.get("stockQty")))
                    .setParameter(9, numOrNull(body.get("perUserLimit")))
                    .setParameter(10, numOrNull(body.get("dailyUserLimit")))
                    .setParameter(11, num(body.getOrDefault("sortOrder", 0)))
                    .setParameter(12, bool(body.getOrDefault("isActive", true)))
                    .executeUpdate();
        } else {
            em.createNativeQuery(
                            "UPDATE game.fish_event_rewards SET event_id=?, reward_code=?, name=?, reward_type=?, point_cost=?, reward_value=?, item_code=?, stock_qty=?, per_user_limit=?, daily_user_limit=?, sort_order=?, is_active=?, updated_at=SYSUTCDATETIME() WHERE id=?")
                    .setParameter(1, eventId)
                    .setParameter(2, str(body.get("rewardCode"), "REWARD" + id.longValue()))
                    .setParameter(3, str(body.get("name"), "Phan thuong"))
                    .setParameter(4, str(body.get("rewardType"), "CHIP"))
                    .setParameter(5, num(body.get("pointCost")))
                    .setParameter(6, numOrNull(body.get("rewardValue")))
                    .setParameter(7, nullableStr(body.get("itemCode")))
                    .setParameter(8, numOrNull(body.get("stockQty")))
                    .setParameter(9, numOrNull(body.get("perUserLimit")))
                    .setParameter(10, numOrNull(body.get("dailyUserLimit")))
                    .setParameter(11, num(body.getOrDefault("sortOrder", 0)))
                    .setParameter(12, bool(body.getOrDefault("isActive", true)))
                    .setParameter(13, id.longValue())
                    .executeUpdate();
        }
        return Map.of("ok", true, "message", "Reward saved");
    }

    @Transactional
    public Map<String, Object> saveItem(Map<String, Object> body) {
        Number id = numOrNull(body.get("id"));
        if (id == null || id.longValue() <= 0) {
            em.createNativeQuery(
                            "INSERT INTO game.fish_item_catalog(item_code,item_name,item_type,rarity,stack_limit,effect_json,icon_key,is_active,created_at,updated_at) VALUES (?,?,?,?,?,?,?,?,SYSUTCDATETIME(),SYSUTCDATETIME())")
                    .setParameter(1, str(body.get("itemCode"), "ITEM" + System.currentTimeMillis()))
                    .setParameter(2, str(body.get("itemName"), "Vat pham"))
                    .setParameter(3, str(body.get("itemType"), "BOOST"))
                    .setParameter(4, str(body.get("rarity"), "COMMON"))
                    .setParameter(5, num(body.getOrDefault("stackLimit", 9999)))
                    .setParameter(6, nullableStr(body.get("effectJson")))
                    .setParameter(7, nullableStr(body.get("iconKey")))
                    .setParameter(8, bool(body.getOrDefault("isActive", true)))
                    .executeUpdate();
        } else {
            em.createNativeQuery(
                            "UPDATE game.fish_item_catalog SET item_code=?, item_name=?, item_type=?, rarity=?, stack_limit=?, effect_json=?, icon_key=?, is_active=?, updated_at=SYSUTCDATETIME() WHERE id=?")
                    .setParameter(1, str(body.get("itemCode"), "ITEM" + id.longValue()))
                    .setParameter(2, str(body.get("itemName"), "Vat pham"))
                    .setParameter(3, str(body.get("itemType"), "BOOST"))
                    .setParameter(4, str(body.get("rarity"), "COMMON"))
                    .setParameter(5, num(body.getOrDefault("stackLimit", 9999)))
                    .setParameter(6, nullableStr(body.get("effectJson")))
                    .setParameter(7, nullableStr(body.get("iconKey")))
                    .setParameter(8, bool(body.getOrDefault("isActive", true)))
                    .setParameter(9, id.longValue())
                    .executeUpdate();
        }
        return Map.of("ok", true, "message", "Item saved");
    }

    private Map<String, Object> roomRow(Object rowObj) {
        Object[] r = (Object[]) rowObj;
        Map<String, Object> m = new LinkedHashMap<>();
        String[] keys = {"roomId","roomCode","roomName","minBet","maxBet","sceneCode","sceneName","betStep","minCannonLevel","maxCannonLevel","speedUnlock","megaUnlock","luckyUnlock","eventPointRate","profileCode","profileName","targetCountMin","targetCountMax","commonWeightRate","goldWeightRate","specialWeightRate","bossWeightRate","jackpotWeightRate","commonHpRate","goldHpRate","specialHpRate","bossHpRate","jackpotHpRate","commonKillRate","goldKillRate","specialKillRate","bossKillRate","jackpotKillRate","bossSpawnCap","jackpotSpawnCap"};
        for (int i = 0; i < keys.length; i++) m.put(keys[i], r[i]);
        return m;
    }

    private Map<String, Object> eventRow(Object rowObj) {
        Object[] r = (Object[]) rowObj;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r[0]); m.put("eventCode", r[1]); m.put("name", r[2]); m.put("eventStatus", r[3]); m.put("startAt", r[4]); m.put("endAt", r[5]); m.put("pointCurrencyCode", r[6]); m.put("description", r[7]);
        return m;
    }

    private Map<String, Object> rewardRow(Object rowObj) {
        Object[] r = (Object[]) rowObj;
        Map<String, Object> m = new LinkedHashMap<>();
        String[] keys = {"id","eventCode","eventId","rewardCode","name","rewardType","pointCost","rewardValue","itemCode","stockQty","perUserLimit","dailyUserLimit","sortOrder","isActive"};
        for (int i = 0; i < keys.length; i++) m.put(keys[i], r[i]);
        return m;
    }

    private Map<String, Object> itemRow(Object rowObj) {
        Object[] r = (Object[]) rowObj;
        Map<String, Object> m = new LinkedHashMap<>();
        String[] keys = {"id","itemCode","itemName","itemType","rarity","stackLimit","iconKey","isActive"};
        for (int i = 0; i < keys.length; i++) m.put(keys[i], r[i]);
        return m;
    }

    private Number num(Object v) { return v instanceof Number n ? n : Long.parseLong(String.valueOf(v)); }
    private Number numOrNull(Object v) { return v == null || String.valueOf(v).isBlank() ? null : num(v); }
    private String str(Object v, String df) { return v == null || String.valueOf(v).isBlank() ? df : String.valueOf(v).trim(); }
    private String nullableStr(Object v) { return v == null || String.valueOf(v).isBlank() ? null : String.valueOf(v).trim(); }
    private BigDecimal dec(Object v) { return v == null || String.valueOf(v).isBlank() ? BigDecimal.ONE : new BigDecimal(String.valueOf(v)); }
    private boolean bool(Object v) { return v instanceof Boolean b ? b : "1".equals(String.valueOf(v)) || "true".equalsIgnoreCase(String.valueOf(v)); }
    private LocalDateTime ts(Object v) { return v == null || String.valueOf(v).isBlank() ? LocalDateTime.now().plusDays(7) : LocalDateTime.parse(String.valueOf(v)); }
}
