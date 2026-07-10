package sopvn.demo.client.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import sopvn.demo.core.dto.GameCardDto;

import java.util.List;

@Repository
public class UserRecentGameRepository {

    private final JdbcTemplate jdbc;

    public UserRecentGameRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void touchByCode(Long userId, String gameCode) {
        if (userId == null || userId <= 0 || gameCode == null || gameCode.isBlank()) return;
        try {
            jdbc.update("""
                MERGE game.user_recent_games WITH (HOLDLOCK) AS target
                USING (
                    SELECT ? AS user_id, id AS game_id
                    FROM game.games
                    WHERE code = ? AND status = N'ACTIVE'
                ) AS source
                ON target.user_id = source.user_id AND target.game_id = source.game_id
                WHEN MATCHED THEN
                    UPDATE SET last_played_at = SYSUTCDATETIME()
                WHEN NOT MATCHED THEN
                    INSERT (user_id, game_id, last_played_at)
                    VALUES (source.user_id, source.game_id, SYSUTCDATETIME());
                """, userId, gameCode.trim());
        } catch (Exception ignored) {
            // Lịch sử gần đây là tính năng phụ: lỗi ghi lịch sử không được làm hỏng luồng mở game.
        }
    }

    public List<GameCardDto> findLatest(Long userId, int limit) {
        if (userId == null || userId <= 0 || limit <= 0) return List.of();
        try {
            return jdbc.query("""
                SELECT TOP (?)
                    g.id, g.code, g.name, g.status,
                    ISNULL(c.code, N'OTHER') AS category_code,
                    ISNULL(c.name, N'Khác') AS category_name,
                    ISNULL(p.code, N'INTERNAL') AS provider_code,
                    ISNULL(p.name, N'GamingHub') AS provider_name,
                    g.min_bet, g.max_bet, g.has_demo,
                    COALESCE(NULLIF(NULLIF(g.thumbnail_url, N''), N'noimage.png'), a.url, N'/client/img/games/default.jpg') AS thumbnail_url,
                    COALESCE(NULLIF(NULLIF(g.banner_url, N''), N'noimage.png'), ba.url, N'/client/img/banner/default.jpg') AS banner_url
                FROM game.user_recent_games urg
                JOIN game.games g ON g.id = urg.game_id
                LEFT JOIN game.game_categories c ON c.id = g.category_id
                LEFT JOIN game.game_providers p ON p.id = g.provider_id
                OUTER APPLY (
                    SELECT TOP 1 ga.url
                    FROM game.game_assets ga
                    WHERE ga.game_id = g.id AND ga.type = N'THUMBNAIL'
                    ORDER BY ga.sort_order ASC, ga.id ASC
                ) a
                OUTER APPLY (
                    SELECT TOP 1 gba.url
                    FROM game.game_assets gba
                    WHERE gba.game_id = g.id AND gba.type = N'BANNER'
                    ORDER BY gba.sort_order ASC, gba.id ASC
                ) ba
                WHERE urg.user_id = ?
                  AND g.status = N'ACTIVE'
                ORDER BY urg.last_played_at DESC, g.id DESC
                """, (rs, rowNum) -> {
                    GameCardDto g = new GameCardDto();
                    g.setId(rs.getLong("id"));
                    g.setCode(rs.getString("code"));
                    g.setName(rs.getString("name"));
                    g.setStatus(rs.getString("status"));
                    g.setCategoryCode(rs.getString("category_code"));
                    g.setCategoryName(rs.getString("category_name"));
                    g.setProviderCode(rs.getString("provider_code"));
                    g.setProviderName(rs.getString("provider_name"));
                    long minBet = rs.getLong("min_bet");
                    if (!rs.wasNull()) g.setMinBet(minBet);
                    long maxBet = rs.getLong("max_bet");
                    if (!rs.wasNull()) g.setMaxBet(maxBet);
                    boolean hasDemo = rs.getBoolean("has_demo");
                    if (!rs.wasNull()) g.setHasDemo(hasDemo);
                    g.setThumbnailUrl(rs.getString("thumbnail_url"));
                    g.setBannerUrl(rs.getString("banner_url"));
                    g.setLaunchUrl(resolveLaunchUrl(g.getCode()));
                    return g;
                }, limit, userId);
        } catch (Exception ignored) {
            return List.of();
        }
    }

    private String resolveLaunchUrl(String code) {
        if (code == null || code.isBlank()) return "/";
        return switch (code) {
            case "HILO_DT_01" -> "/gamedt/hilo";
            case "PLINKO_DT_01" -> "/gamedt/plinko";
            case "MINES_DT_01" -> "/gamedt/mines";
            case "JEWEL_DT_01" -> "/gamedt/jewel";
            default -> "/games/" + code + "/play";
        };
    }
}
