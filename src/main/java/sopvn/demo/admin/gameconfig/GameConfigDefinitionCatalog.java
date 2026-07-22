package sopvn.demo.admin.gameconfig;

import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Danh mục biểu mẫu cấu hình nằm trong code, không tạo thêm bảng DB.
 *
 * Khi thêm game mới, lập trình viên đăng ký definition tại đây và bảo đảm engine
 * thật sự đọc đúng các key được công bố. Admin chỉ thay giá trị, không tự đặt tên
 * key kỹ thuật mới.
 */
@Service
public class GameConfigDefinitionCatalog {

    public record Field(
            String key,
            String label,
            String type,
            Object defaultValue,
            BigDecimal min,
            BigDecimal max,
            boolean required,
            boolean readOnly,
            List<String> options,
            String help,
            String group
    ) {}

    public record Definition(
            String gameCode,
            String displayName,
            String engine,
            List<Field> ruleFields,
            List<Field> oddsFields
    ) {}

    private final Map<String, Definition> definitions;

    public GameConfigDefinitionCatalog() {
        Map<String, Definition> map = new LinkedHashMap<>();

        register(map, definition("BACCARAT_01", "Baccarat", "BACCARAT_AI_LIVE",
                List.of(
                        text("engine", "Bộ máy xử lý", "BACCARAT_AI_LIVE", true, true, "Mã engine do lập trình viên đăng ký.", "Hệ thống"),
                        integer("minBet", "Cược tối thiểu", 10, 1, 1_000_000_000, false, "Áp dụng cho từng cửa cược từ ván kế tiếp.", "Giới hạn"),
                        integer("maxBet", "Cược tối đa mỗi cửa", 60_000, 1, 1_000_000_000, false, "Một cửa cược không được vượt mức này.", "Giới hạn"),
                        integer("bettingSeconds", "Thời gian nhận cược", 18, 5, 120, false, "Đơn vị giây.", "Thời gian"),
                        integer("lockedSeconds", "Thời gian khóa cược trước khi chia", 2, 0, 20, false, "Đơn vị giây.", "Thời gian"),
                        integer("dealingSeconds", "Thời gian chia và lật bài", 6, 1, 30, false, "Đơn vị giây.", "Thời gian"),
                        integer("settledSeconds", "Thời gian hiển thị kết quả", 7, 1, 30, false, "Đơn vị giây.", "Thời gian"),
                        bool("enablePairBets", "Cho phép cược Đôi", true, "Bật/tắt Player Pair và Banker Pair.", "Cửa cược"),
                        bool("enableSizeBets", "Cho phép cược Lớn/Nhỏ", true, "Bật/tắt Big và Small.", "Cửa cược"),
                        bool("enableDragonBets", "Cho phép cược Dragon", true, "Bật/tắt Player Dragon và Banker Dragon.", "Cửa cược")
                ),
                List.of(
                        decimal("PLAYER", "Tay con thắng", "2.00", "1.01", "1000", true, "Tổng tiền nhận = cược × hệ số.", "Cửa chính"),
                        decimal("BANKER", "Nhà cái thắng", "1.95", "1.01", "1000", true, "Đã gồm cách xử lý hoa hồng theo engine hiện tại.", "Cửa chính"),
                        decimal("TIE", "Hòa", "9.00", "1.01", "1000", true, "Hệ số trả cho cửa Hòa.", "Cửa chính"),
                        decimal("PLAYER_PAIR", "Đôi Tay con", "12.00", "1.01", "1000", false, "Chỉ dùng khi luật bật cược Đôi.", "Cửa phụ"),
                        decimal("BANKER_PAIR", "Đôi Nhà cái", "12.00", "1.01", "1000", false, "Chỉ dùng khi luật bật cược Đôi.", "Cửa phụ"),
                        decimal("BIG", "Lớn", "1.50", "1.01", "1000", false, "Chỉ dùng khi luật bật Lớn/Nhỏ.", "Cửa phụ"),
                        decimal("SMALL", "Nhỏ", "2.50", "1.01", "1000", false, "Chỉ dùng khi luật bật Lớn/Nhỏ.", "Cửa phụ")
                )));

        register(map, definition("TAIXIU_01", "Tài Xỉu", "TAIXIU_RNG_V1",
                List.of(
                        text("engine", "Bộ máy xử lý", "TAIXIU_RNG_V1", true, true, "Mã engine do lập trình viên đăng ký.", "Hệ thống"),
                        integer("minBet", "Cược tối thiểu", 10, 1, 1_000_000_000, false, "Tổng cược tối thiểu của người chơi.", "Giới hạn"),
                        integer("maxBet", "Cược tối đa mỗi cửa", 60_000, 1, 1_000_000_000, false, "Mức tối đa cho một cửa.", "Giới hạn"),
                        integer("bettingSeconds", "Thời gian nhận cược", 10, 5, 120, false, "Đơn vị giây.", "Thời gian"),
                        integer("revealSeconds", "Thời gian công bố kết quả", 5, 1, 30, false, "Đơn vị giây.", "Thời gian")
                ),
                List.of(
                        decimal("TAI", "Tài", "1.985", "1.01", "1000", true, "Tổng tiền nhận = cược × hệ số.", "Cửa chính"),
                        decimal("XIU", "Xỉu", "1.985", "1.01", "1000", true, "Tổng tiền nhận = cược × hệ số.", "Cửa chính")
                )));

        register(map, definition("MINES_DT_01", "Mines", "MINES_DT_V1",
                List.of(
                        text("engine", "Bộ máy xử lý", "MINES_DT_V1", true, true, "Mã engine do lập trình viên đăng ký.", "Hệ thống"),
                        integer("minBet", "Cược tối thiểu", 10, 1, 1_000_000_000, false, "Mức cược thấp nhất mà engine Mines đang đọc.", "Giới hạn"),
                        integer("gridSize", "Tổng số ô", 25, 9, 100, false, "Ví dụ 25 tương ứng lưới 5×5.", "Bàn chơi"),
                        integer("minMines", "Số bom tối thiểu", 1, 1, 99, false, "Phải nhỏ hơn tổng số ô.", "Bàn chơi"),
                        integer("maxMines", "Số bom tối đa", 24, 1, 99, false, "Phải nhỏ hơn tổng số ô.", "Bàn chơi")
                ),
                List.of(decimal("houseFactor", "Hệ số hoàn trả", "0.97", "0.01", "1.00", true, "Giảm hệ số lý thuyết để tạo lợi thế nhà cái.", "Công thức"))));

        register(map, definition("PLINKO_DT_01", "Plinko", "PLINKO_DT_V1",
                List.of(
                        text("engine", "Bộ máy xử lý", "PLINKO_DT_V1", true, true, "Mã engine do lập trình viên đăng ký.", "Hệ thống"),
                        integer("minRows", "Số hàng tối thiểu", 8, 4, 32, false, "Số hàng đinh ít nhất.", "Bàn chơi"),
                        integer("maxRows", "Số hàng tối đa", 16, 4, 32, false, "Số hàng đinh nhiều nhất.", "Bàn chơi"),
                        integer("defaultRows", "Số hàng mặc định", 14, 4, 32, false, "Phải nằm trong giới hạn hàng.", "Bàn chơi"),
                        select("defaultRisk", "Mức rủi ro mặc định", "MEDIUM", List.of("LOW", "MEDIUM", "HIGH"), "Mức được chọn khi người chơi mới vào game.", "Bàn chơi")
                ),
                List.of(
                        json("multipliers", "Bảng hệ số theo số hàng", "{}", false, "Dạng {\"14\":{\"LOW\":[...],\"MEDIUM\":[...],\"HIGH\":[...]}}.", "Bảng payout"),
                        json("defaultAnchors", "Mốc hệ số mặc định", "{}", false, "Dùng khi chưa có bảng đầy đủ cho số hàng.", "Bảng payout")
                )));

        register(map, definition("HILO_DT_01", "HiLo", "HILO_DT_V1",
                List.of(
                        text("engine", "Bộ máy xử lý", "HILO_DT_V1", true, true, "Mã engine do lập trình viên đăng ký.", "Hệ thống"),
                        integer("skipLimit", "Số lần bỏ qua lá tối đa", 3, 0, 20, false, "Giới hạn Skip trong một lượt chơi.", "Cách chơi")
                ),
                List.of(decimal("houseFactor", "Hệ số hoàn trả", "0.98", "0.01", "1.00", true, "Nhân vào hệ số xác suất High/Same/Low.", "Công thức"))));

        register(map, definition("JEWEL_DT_01", "Jewel Clicker", "JEWEL_DT_V1",
                List.of(
                        text("engine", "Bộ máy xử lý", "JEWEL_DT_V1", true, true, "Mã engine do lập trình viên đăng ký.", "Hệ thống"),
                        integer("minBet", "Cược tối thiểu", 10, 1, 1_000_000_000, false, "Mức cược thấp nhất mà engine Jewel đang đọc.", "Giới hạn")
                ),
                List.of(
                        decimal("stage1Step", "Mỗi click giai đoạn 1 tăng", "0.01", "0", "1000", true, "Áp dụng click 1–10.", "Hệ số"),
                        decimal("stage2Base", "Hệ số đầu giai đoạn 2", "1.10", "1", "1000000", true, "Áp dụng từ click 11.", "Hệ số"),
                        decimal("stage2Step", "Mỗi click giai đoạn 2 tăng", "0.10", "0", "1000", true, "Áp dụng click 11–99.", "Hệ số"),
                        decimal("stage3Base", "Hệ số đầu giai đoạn 3", "10.00", "1", "1000000", true, "Áp dụng từ click 100.", "Hệ số"),
                        decimal("stage3Step", "Mỗi click giai đoạn 3 tăng", "1.00", "0", "10000", true, "Áp dụng click 100–189.", "Hệ số"),
                        decimal("stage4Base", "Hệ số đầu giai đoạn 4", "100.00", "1", "1000000", true, "Áp dụng từ click 190.", "Hệ số"),
                        decimal("stage4Step", "Mỗi click giai đoạn 4 tăng", "10.00", "0", "100000", true, "Áp dụng sau click 189.", "Hệ số"),
                        decimal("maxMultiplier", "Hệ số tối đa", "1000.00", "1", "1000000", true, "Không cashout vượt mức này.", "Giới hạn"),
                        decimal("riskBaseStage1", "Rủi ro cơ bản giai đoạn 1", "0.03", "0", "1", true, "Giá trị 0–1.", "Rủi ro"),
                        decimal("riskStepStage1", "Rủi ro tăng mỗi click giai đoạn 1", "0.005", "0", "1", true, "Giá trị 0–1.", "Rủi ro"),
                        decimal("riskBaseStage2", "Rủi ro cơ bản giai đoạn 2", "0.10", "0", "1", true, "Giá trị 0–1.", "Rủi ro"),
                        decimal("riskStepStage2", "Rủi ro tăng mỗi click giai đoạn 2", "0.006", "0", "1", true, "Giá trị 0–1.", "Rủi ro"),
                        decimal("riskBaseStage3", "Rủi ro cơ bản giai đoạn 3", "0.25", "0", "1", true, "Giá trị 0–1.", "Rủi ro"),
                        decimal("riskStepStage3", "Rủi ro tăng mỗi click giai đoạn 3", "0.0043", "0", "1", true, "Giá trị 0–1.", "Rủi ro"),
                        decimal("riskBaseStage4", "Rủi ro cơ bản giai đoạn 4", "0.42", "0", "1", true, "Giá trị 0–1.", "Rủi ro"),
                        decimal("riskStepStage4", "Rủi ro tăng mỗi click giai đoạn 4", "0.0033", "0", "1", true, "Giá trị 0–1.", "Rủi ro"),
                        decimal("riskAfter99", "Rủi ro từ click 100 trở đi", "0.60", "0", "1", true, "Giá trị 0–1.", "Rủi ro"),
                        decimal("riskAt10", "Rủi ro khi hệ số ≥10x", "0.60", "0", "1", true, "Giá trị 0–1.", "Rủi ro"),
                        decimal("riskAt100", "Rủi ro khi hệ số ≥100x", "0.75", "0", "1", true, "Giá trị 0–1.", "Rủi ro"),
                        decimal("riskAt500", "Rủi ro khi hệ số ≥500x", "0.90", "0", "1", true, "Giá trị 0–1.", "Rủi ro")
                )));

        register(map, definition("CRASH_01", "Máy bay Crash", "CRASH_V1",
                List.of(
                        text("engine", "Bộ máy xử lý", "CRASH_V1", true, true, "Mã engine do lập trình viên đăng ký.", "Hệ thống"),
                        integer("minBet", "Cược tối thiểu", 10, 1, 1_000_000_000, false, "Mức cược thấp nhất.", "Giới hạn"),
                        integer("maxBet", "Cược tối đa", 60_000, 1, 1_000_000_000, false, "Mức cược cao nhất.", "Giới hạn"),
                        integer("countdownSeconds", "Thời gian chờ đặt cược", 5, 2, 60, false, "Đơn vị giây.", "Thời gian"),
                        decimal("maxAutoCashout", "Ngưỡng Auto Cashout tối đa", "1000.00", "1.01", "1000000", false, "Người chơi không thể nhập cao hơn mức này.", "Giới hạn")
                ),
                List.of(decimal("houseFactor", "Hệ số hoàn trả", "0.99", "0.01", "1.00", true, "Dùng khi sinh điểm Crash; 0.99 tương đương house edge khoảng 1%.", "Công thức"))));

        // FISH_01 chưa công bố definition vì engine hiện chỉ snapshot cấu hình,
        // chưa đọc giá trị tùy chỉnh. UI sẽ yêu cầu lập trình viên đăng ký trước,
        // tránh admin lưu một cấu hình tưởng có tác dụng nhưng game không sử dụng.

        register(map, definition("SLOTS_MJ_01", "Slot Mạt chược", "SLOTS_MJ_V1",
                List.of(
                        text("engine", "Bộ máy xử lý", "SLOTS_MJ_V1", true, true, "Mã engine do lập trình viên đăng ký.", "Hệ thống"),
                        integer("minBet", "Cược tối thiểu", 10, 1, 1_000_000_000, false, "Mức cược thấp nhất.", "Giới hạn"),
                        integer("maxBet", "Cược tối đa", 40_000, 1, 1_000_000_000, false, "Mức cược cao nhất.", "Giới hạn"),
                        integer("buyFeatureCostX", "Giá mua tính năng (x cược)", 75, 1, 10_000, false, "Chi phí mua Scatter.", "Tính năng")
                ),
                List.of()));

        register(map, definition("QC_01", "Slot Quyết Chiến", "QC_RNG_3600",
                List.of(
                        text("engine", "Bộ máy xử lý", "QC_RNG_3600", true, true, "Mã engine do lập trình viên đăng ký.", "Hệ thống"),
                        integer("minBet", "Cược tối thiểu", 1, 1, 1_000_000_000, false, "Mức cược thấp nhất.", "Giới hạn"),
                        integer("maxBet", "Cược tối đa", 40_000, 1, 1_000_000_000, false, "Mức cược cao nhất.", "Giới hạn"),
                        integer("buyFeatureCostX", "Giá mua vòng quay miễn phí (x cược)", 50, 1, 10_000, false, "Chi phí mua tính năng.", "Tính năng"),
                        integer("maxMultiplier", "Hệ số chuỗi tối đa", 1024, 1, 1_000_000, false, "Giới hạn multiplier cascade.", "Giới hạn"),
                        integer("maxCascades", "Số cascade tối đa", 20, 1, 1000, false, "Dừng chuỗi khi đạt giới hạn.", "Giới hạn"),
                        decimal("maxWinX", "Hệ số thắng tối đa", "5000", "1", "1000000", false, "Tổng tiền nhận không vượt cược × mức này.", "Giới hạn"),
                        integer("freeSpinStartMultiplier", "Hệ số đầu Free Spin", 8, 1, 1000, false, "Multiplier khi bắt đầu vòng miễn phí.", "Tính năng")
                ),
                List.of(
                        integerField("payDiv", "Hệ số chia payout", 5, 1, 1_000_000, true, "Giá trị dùng trong công thức trả thưởng.", "Công thức"),
                        decimal("jackpotChance", "Xác suất Jackpot", "0.00025", "0", "1", false, "Giá trị 0–1.", "Jackpot"),
                        json("payTable", "Bảng payout biểu tượng", "{}", false, "Bảng trả thưởng theo biểu tượng và số lượng.", "Bảng payout")
                )));

        definitions = Map.copyOf(map);
    }

    public Map<String, Definition> all() {
        return definitions;
    }

    public Definition find(String gameCode) {
        if (gameCode == null) return null;
        return definitions.get(gameCode.trim().toUpperCase(Locale.ROOT));
    }

    public boolean supports(String gameCode) {
        return find(gameCode) != null;
    }

    public List<String> validateRule(String gameCode, Map<String, Object> json) {
        Definition definition = find(gameCode);
        if (definition == null) {
            return List.of("Game " + gameCode + " chưa được lập trình viên đăng ký biểu mẫu cấu hình. Không thể tự thêm key kỹ thuật từ trang admin.");
        }
        List<String> errors = validateFields(definition.ruleFields(), json, "luật vận hành");
        Object engine = json == null ? null : json.get("engine");
        if (engine == null || !definition.engine().equalsIgnoreCase(String.valueOf(engine).trim())) {
            errors.add("Bộ máy xử lý phải là " + definition.engine() + " đối với game " + definition.displayName() + ".");
        }
        validateCommonRelations(json, errors);
        return errors;
    }

    public List<String> validateOdds(String gameCode, Map<String, Object> json) {
        Definition definition = find(gameCode);
        if (definition == null) {
            return List.of("Game " + gameCode + " chưa được lập trình viên đăng ký biểu mẫu tỷ lệ trả thưởng.");
        }
        Map<String, Object> values = oddsValues(json);
        List<String> errors = validateFields(definition.oddsFields(), values, "tỷ lệ trả thưởng");
        Object jsonGameCode = json == null ? null : json.get("gameCode");
        if (jsonGameCode == null || !definition.gameCode().equalsIgnoreCase(String.valueOf(jsonGameCode).trim())) {
            errors.add("Bộ tỷ lệ phải được gắn đúng gameCode=" + definition.gameCode() + ".");
        }
        return errors;
    }

    public Set<String> knownGameCodes() {
        return definitions.keySet();
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> oddsValues(Map<String, Object> json) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (json == null) return out;
        Object nested = json.get("odds");
        if (nested instanceof Map<?, ?> raw) {
            raw.forEach((key, value) -> {
                if (key != null) out.put(String.valueOf(key), value);
            });
        }
        for (Map.Entry<String, Object> entry : json.entrySet()) {
            if (!List.of("gameCode", "profileType", "odds").contains(entry.getKey())) {
                out.putIfAbsent(entry.getKey(), entry.getValue());
            }
        }
        return out;
    }

    private List<String> validateFields(List<Field> fields, Map<String, Object> values, String section) {
        List<String> errors = new ArrayList<>();
        Map<String, Object> safe = values == null ? Map.of() : values;
        for (Field field : fields) {
            Object value = getByPath(safe, field.key());
            if (value == null || (value instanceof String s && s.isBlank())) {
                if (field.required()) errors.add("Thiếu “" + field.label() + "” trong " + section + ".");
                continue;
            }
            switch (field.type()) {
                case "INTEGER" -> validateNumber(field, value, true, errors);
                case "DECIMAL" -> validateNumber(field, value, false, errors);
                case "BOOLEAN" -> {
                    if (!(value instanceof Boolean) && !List.of("true", "false").contains(String.valueOf(value).toLowerCase(Locale.ROOT))) {
                        errors.add("“" + field.label() + "” phải là Bật hoặc Tắt.");
                    }
                }
                case "SELECT" -> {
                    if (field.options() != null && field.options().stream().noneMatch(option -> option.equalsIgnoreCase(String.valueOf(value)))) {
                        errors.add("“" + field.label() + "” phải thuộc một trong các giá trị: " + String.join(", ", field.options()) + ".");
                    }
                }
                case "JSON" -> {
                    if (!(value instanceof Map<?, ?>) && !(value instanceof List<?>)) {
                        errors.add("“" + field.label() + "” phải là JSON object hoặc array.");
                    }
                }
                default -> { }
            }
        }
        return errors;
    }

    private void validateNumber(Field field, Object value, boolean integer, List<String> errors) {
        BigDecimal number;
        try {
            number = new BigDecimal(String.valueOf(value));
            if (integer && number.stripTrailingZeros().scale() > 0) {
                errors.add("“" + field.label() + "” phải là số nguyên.");
                return;
            }
        } catch (Exception ex) {
            errors.add("“" + field.label() + "” phải là số hợp lệ.");
            return;
        }
        if (field.min() != null && number.compareTo(field.min()) < 0) {
            errors.add("“" + field.label() + "” không được nhỏ hơn " + field.min().stripTrailingZeros().toPlainString() + ".");
        }
        if (field.max() != null && number.compareTo(field.max()) > 0) {
            errors.add("“" + field.label() + "” không được lớn hơn " + field.max().stripTrailingZeros().toPlainString() + ".");
        }
    }

    private void validateCommonRelations(Map<String, Object> json, List<String> errors) {
        BigDecimal minBet = number(getByPath(json, "minBet"));
        BigDecimal maxBet = number(getByPath(json, "maxBet"));
        if (minBet != null && maxBet != null && minBet.compareTo(maxBet) > 0) {
            errors.add("Cược tối thiểu không được lớn hơn cược tối đa.");
        }
        BigDecimal gridSize = number(getByPath(json, "gridSize"));
        BigDecimal minMines = number(getByPath(json, "minMines"));
        BigDecimal maxMines = number(getByPath(json, "maxMines"));
        if (gridSize != null && maxMines != null && maxMines.compareTo(gridSize) >= 0) {
            errors.add("Số bom tối đa phải nhỏ hơn tổng số ô.");
        }
        if (minMines != null && maxMines != null && minMines.compareTo(maxMines) > 0) {
            errors.add("Số bom tối thiểu không được lớn hơn số bom tối đa.");
        }
        BigDecimal minRows = number(getByPath(json, "minRows"));
        BigDecimal maxRows = number(getByPath(json, "maxRows"));
        BigDecimal defaultRows = number(getByPath(json, "defaultRows"));
        if (minRows != null && maxRows != null && minRows.compareTo(maxRows) > 0) {
            errors.add("Số hàng tối thiểu không được lớn hơn số hàng tối đa.");
        }
        if ((defaultRows != null && minRows != null && defaultRows.compareTo(minRows) < 0)
                || (defaultRows != null && maxRows != null && defaultRows.compareTo(maxRows) > 0)) {
            errors.add("Số hàng mặc định phải nằm trong giới hạn hàng.");
        }
    }

    private Object getByPath(Map<String, Object> root, String path) {
        if (root == null || path == null) return null;
        Object current = root;
        for (String part : path.split("\\.")) {
            if (!(current instanceof Map<?, ?> map)) return null;
            current = map.get(part);
        }
        return current;
    }

    private BigDecimal number(Object value) {
        if (value == null) return null;
        try { return new BigDecimal(String.valueOf(value)); }
        catch (Exception ex) { return null; }
    }

    private static void register(Map<String, Definition> map, Definition definition) {
        map.put(definition.gameCode().toUpperCase(Locale.ROOT), definition);
    }

    private static Definition definition(String code, String name, String engine, List<Field> rules, List<Field> odds) {
        return new Definition(code, name, engine, rules, odds);
    }

    private static Field text(String key, String label, String def, boolean required, boolean readOnly, String help, String group) {
        return new Field(key, label, "TEXT", def, null, null, required, readOnly, List.of(), help, group);
    }

    private static Field integer(String key, String label, int def, int min, int max, boolean required, String help, String group) {
        return integerField(key, label, def, min, max, required, help, group);
    }

    private static Field integerField(String key, String label, int def, int min, int max, boolean required, String help, String group) {
        return new Field(key, label, "INTEGER", def, BigDecimal.valueOf(min), BigDecimal.valueOf(max), required, false, List.of(), help, group);
    }

    private static Field decimal(String key, String label, String def, String min, String max, boolean required, String help, String group) {
        return new Field(key, label, "DECIMAL", new BigDecimal(def), new BigDecimal(min), new BigDecimal(max), required, false, List.of(), help, group);
    }

    private static Field bool(String key, String label, boolean def, String help, String group) {
        return new Field(key, label, "BOOLEAN", def, null, null, false, false, List.of(), help, group);
    }

    private static Field select(String key, String label, String def, List<String> options, String help, String group) {
        return new Field(key, label, "SELECT", def, null, null, false, false, options, help, group);
    }

    private static Field json(String key, String label, String def, boolean required, String help, String group) {
        Object defaultValue = "[]".equals(def) ? List.of() : Map.of();
        return new Field(key, label, "JSON", defaultValue, null, null, required, false, List.of(), help, group);
    }
}
