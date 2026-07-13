package sopvn.demo.core.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import sopvn.demo.core.dto.GameCardDto;
import sopvn.demo.core.dto.GameTagFilterDto;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class GameTagFilterService {

    private final JdbcTemplate jdbc;

    public GameTagFilterService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Gắn danh sách mã/tên tag ACTIVE vào từng GameCardDto.
     * Dữ liệu được giữ dạng CSV để Thymeleaf và JavaScript lọc nhanh, không phát sinh N+1 query.
     */
    public List<GameCardDto> enrichGames(List<GameCardDto> games) {
        if (games == null || games.isEmpty()) {
            return games == null ? Collections.emptyList() : games;
        }

        List<Long> gameIds = games.stream()
                .filter(game -> game != null && game.getId() != null && game.getId() > 0)
                .map(GameCardDto::getId)
                .distinct()
                .toList();

        if (gameIds.isEmpty()) {
            return games;
        }

        // game_id -> (tag_code -> tag_name), giữ đúng thứ tự code/name.
        Map<Long, LinkedHashMap<String, String>> tagsByGame = new LinkedHashMap<>();

        try {
            String placeholders = String.join(",", Collections.nCopies(gameIds.size(), "?"));
            String sql = """
                    SELECT m.game_id, t.code, t.name
                    FROM game.game_tag_map m
                    JOIN game.game_tags t ON t.id = m.tag_id
                    WHERE t.active = 1
                      AND m.game_id IN (%s)
                    ORDER BY t.id ASC, t.code ASC
                    """.formatted(placeholders);

            jdbc.query(sql, rs -> {
                long gameId = rs.getLong("game_id");
                String code = normalizeCode(rs.getString("code"));
                String name = clean(rs.getString("name"));
                if (!code.isBlank()) {
                    tagsByGame.computeIfAbsent(gameId, ignored -> new LinkedHashMap<>())
                            .putIfAbsent(code, name.isBlank() ? code : name);
                }
            }, gameIds.toArray());
        } catch (Exception ignored) {
            // Hệ thống vẫn hiển thị game bình thường nếu DB cũ chưa có bảng tag.
        }

        for (GameCardDto game : games) {
            if (game == null || game.getId() == null) {
                continue;
            }
            Map<String, String> tags = tagsByGame.getOrDefault(game.getId(), new LinkedHashMap<>());
            game.setTagCodes(String.join(",", tags.keySet()));
            game.setTagNames(String.join(",", tags.values()));
        }
        return games;
    }

    /**
     * Trả về các tag ACTIVE thực sự có game trong danh sách hiện tại, kèm số lượng game.
     */
    public List<GameTagFilterDto> buildAvailableFilters(List<GameCardDto> games) {
        Map<String, Long> counts = new LinkedHashMap<>();
        if (games != null) {
            for (GameCardDto game : games) {
                if (game == null) {
                    continue;
                }
                for (String code : splitCodes(game.getTagCodes())) {
                    counts.merge(code, 1L, Long::sum);
                }
            }
        }

        if (counts.isEmpty()) {
            return Collections.emptyList();
        }

        List<GameTagFilterDto> result = new ArrayList<>();
        for (GameTagFilterDto tag : findActiveTags()) {
            long count = counts.getOrDefault(normalizeCode(tag.getCode()), 0L);
            if (count > 0) {
                tag.setGameCount(count);
                result.add(tag);
            }
        }
        return result;
    }


    /**
     * Dùng cho trang chủ: luôn hiển thị toàn bộ tag ACTIVE, kể cả tag chưa có game.
     * Nhờ vậy người dùng nhìn thấy ngay thanh lọc và admin dễ kiểm tra dữ liệu mapping.
     */
    public List<GameTagFilterDto> buildAllActiveFilters(List<GameCardDto> games) {
        Map<String, Long> counts = new LinkedHashMap<>();
        if (games != null) {
            for (GameCardDto game : games) {
                if (game == null) {
                    continue;
                }
                for (String code : splitCodes(game.getTagCodes())) {
                    counts.merge(code, 1L, Long::sum);
                }
            }
        }

        List<GameTagFilterDto> result = findActiveTags();
        for (GameTagFilterDto tag : result) {
            tag.setGameCount(counts.getOrDefault(normalizeCode(tag.getCode()), 0L));
        }
        return result;
    }

    public List<GameTagFilterDto> findActiveTags() {
        try {
            return jdbc.query("""
                    SELECT id, code, name
                    FROM game.game_tags
                    WHERE active = 1
                    ORDER BY id ASC, code ASC
                    """, (rs, rowNum) -> new GameTagFilterDto(
                    rs.getLong("id"),
                    normalizeCode(rs.getString("code")),
                    clean(rs.getString("name")),
                    0L
            ));
        } catch (Exception ignored) {
            return Collections.emptyList();
        }
    }

    private List<String> splitCodes(String raw) {
        if (raw == null || raw.isBlank()) {
            return Collections.emptyList();
        }
        List<String> result = new ArrayList<>();
        for (String part : raw.split(",")) {
            String code = normalizeCode(part);
            if (!code.isBlank() && !result.contains(code)) {
                result.add(code);
            }
        }
        return result;
    }

    private String normalizeCode(String value) {
        return clean(value).toUpperCase(Locale.ROOT);
    }

    private String clean(String value) {
        return value == null ? "" : value.trim();
    }
}
