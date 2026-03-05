package sopvn.demo.core.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.NoResultException;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import sopvn.demo.core.dto.GameDetailDto;

@Repository
public class GameRepository {

    @PersistenceContext(unitName = "core")
    private EntityManager coreEm;

    @PersistenceContext(unitName = "history")
    private EntityManager historyEm;

    @Transactional(readOnly = true)
    public GameDetailDto findActiveGameByCode(String code) {
        String sql = """
            SELECT TOP 1
                g.id, g.code, g.name, g.status,
                g.min_bet, g.max_bet,
                COALESCE(g.thumbnail_url, a.url) AS thumbnail_url
            FROM game.games g
            OUTER APPLY (
                SELECT TOP 1 url
                FROM game.game_assets
                WHERE game_id = g.id AND type = N'THUMBNAIL'
                ORDER BY sort_order ASC, id ASC
            ) a
            WHERE g.code = ? AND g.status = N'ACTIVE'
        """;

        try {
            Object[] r = (Object[]) coreEm.createNativeQuery(sql)
                    .setParameter(1, code)
                    .getSingleResult();
            GameDetailDto d = new GameDetailDto();
            d.setId(((Number) r[0]).longValue());
            d.setCode((String) r[1]);
            d.setName((String) r[2]);
            d.setStatus((String) r[3]);
            d.setMinBet(((Number) r[4]).longValue());
            d.setMaxBet(((Number) r[5]).longValue());
            d.setThumbnailUrl(r[6] != null ? String.valueOf(r[6]) : null);
            return d;
        } catch (NoResultException e) {
            return null;
        }
    }

    @Transactional
    public long nextRoundNoForGameNoRoom(long gameId) {
        // Serialize per-game round_no allocation using UPDLOCK+HOLDLOCK
        String sql = """
            SELECT ISNULL(MAX(round_no), 0) + 1
            FROM game.game_rounds WITH (UPDLOCK, HOLDLOCK)
            WHERE game_id = ? AND room_id IS NULL
        """;
        Object v = historyEm.createNativeQuery(sql)
                .setParameter(1, gameId)
                .getSingleResult();
        return v == null ? 1L : ((Number) v).longValue();
    }
}
