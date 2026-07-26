package sopvn.demo.game.service;

import java.sql.Date;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import sopvn.demo.game.dto.LeaderboardEntryRowDto;
import sopvn.demo.game.entity.LeaderboardEntity;
import sopvn.demo.game.repository.LeaderBoardEntryRepository;
import sopvn.demo.game.repository.LeaderBoardRepository;

@Service
public class LeaderBoardService {

	private static final String CORE_DB = "CasinoSimPlatform_Core";
	private static final String HISTORY_DB = "CasinoSimPlatform_History";
	private static final String SCOPE_DAILY = "DAILY";
	private static final String SCOPE_WEEKLY = "WEEKLY";
	private static final String SCOPE_MONTHLY = "MONTHLY";
	/**
	 * Kỳ BXH tính theo giờ Việt Nam: ngày mới 00:00 VN, tuần mới thứ 2 00:00 VN,
	 * tháng mới ngày 1 00:00 VN. History DB đang ghi thời gian bằng
	 * SYSUTCDATETIME(), nên khi query phải đổi mốc VN sang UTC để không bị lệch
	 * ngày/trễ trả thưởng.
	 */
	private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

	@Autowired
	private LeaderBoardRepository leaderBoardRepository;
	@Autowired
	private LeaderBoardEntryRepository leaderboardEntryRepository;
	@Autowired
	private JdbcTemplate jdbcTemplate;

	public Page<LeaderboardEntity> getPaging(long gameId, int page, int size) {
		try {
			if (page < 0)
				page = 0;
			if (size <= 0)
				size = 10;
			return leaderBoardRepository.findTopLeaderBoard(gameId, PageRequest.of(page, size));
		} catch (Exception e) {
			e.printStackTrace();
			return Page.empty();
		}
	}

	private int validateLeaderboard(Long gameId, String scope, LocalDate start, LocalDate end) {

		if (gameId == null || scope == null || start == null || end == null) {
			return 0;
		}


		if (end.isBefore(start)) {
			return 3;
		}


		LocalDate today = LocalDate.now();

		if (start.isBefore(today)) {
			return 6;
		}

		if ("WEEKLY".equalsIgnoreCase(scope)) {

			if (start.getDayOfWeek() != DayOfWeek.MONDAY) {
				return 4;
			}

			if (end.getDayOfWeek() != DayOfWeek.SUNDAY) {
				return 4;
			}

			if (!end.equals(start.plusDays(6))) {
				return 4;
			}
		}

		if ("MONTHLY".equalsIgnoreCase(scope)) {

			if (start.getDayOfMonth() != 1) {
				return 5;
			}

			if (end.getDayOfMonth() != end.lengthOfMonth()) {
				return 5;
			}

			if (start.getMonth() != end.getMonth() || start.getYear() != end.getYear()) {
				return 5;
			}
		}

		return 1;
	}

	public int add(LeaderboardEntity item) {

		try {

			int validate = validateLeaderboard(item.getGame().getId(), item.getScope(), item.getPeriodStart(),
					item.getPeriodEnd());

			if (validate != 1) {
				return validate;
			}

			boolean overlap = leaderBoardRepository.existsOverlap(item.getGame().getId(), item.getScope(),
					item.getPeriodStart(), item.getPeriodEnd());

			if (overlap) {
				return 2;
			}

			leaderBoardRepository.save(item);

			return 1;

		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
	}

	public int update(LeaderboardEntity item) {

		try {

			int validate = validateLeaderboard(item.getGame().getId(), item.getScope(), item.getPeriodStart(),
					item.getPeriodEnd());

			if (validate != 1) {
				return validate;
			}

			boolean overlap = leaderBoardRepository.existsOverlapForUpdate(item.getGame().getId(), item.getScope(),
					item.getPeriodStart(), item.getPeriodEnd(), item.getId());

			if (overlap) {
				return 2;
			}

			leaderBoardRepository.save(item);

			return 1;

		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
	}

	public int delete(long id) {
		try {
			if (!leaderBoardRepository.existsById(id))
				return 0;
			leaderBoardRepository.deleteById(id);
			return 1;
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
	}

	public LeaderboardEntity getLeaderboardById(long id) {
		try {
			return leaderBoardRepository.findById(id).orElse(null);
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}

	@Scheduled(fixedDelay = 300000L, initialDelay = 30000L)
	public void rebuildCurrentLeaderboardsScheduled() {
		try {
			rebuildCurrentLeaderboards();
		} catch (Exception e) {
			e.printStackTrace();
		}
	}

	/**
	 * Dùng cho API BXH: mở trang là rebuild lại ngay để chắc chắn có điểm mới từ
	 * History DB.
	 */
	@Transactional
	public void rebuildCurrentLeaderboards() {
		LocalDate today = LocalDate.now(BUSINESS_ZONE);
		rebuildLeaderboardsByPayoutForAllGames(SCOPE_DAILY, today, today.plusDays(1));

		LocalDate weekStart = today.with(DayOfWeek.MONDAY);
		rebuildLeaderboardsByPayoutForAllGames(SCOPE_WEEKLY, weekStart, weekStart.plusDays(7));

		LocalDate monthStart = today.withDayOfMonth(1);
		rebuildLeaderboardsByPayoutForAllGames(SCOPE_MONTHLY, monthStart, monthStart.plusMonths(1));
	}

	/**
	 * Dùng cho thưởng BXH: rebuild lại kỳ đã kết thúc trước khi tạo nhiệm vụ chờ
	 * nhận.
	 */
	
	@Transactional
	public void rebuildClosedLeaderboardsForRewards() {
		LocalDate today = LocalDate.now(BUSINESS_ZONE);

		LocalDate yesterday = today.minusDays(1);
		rebuildLeaderboardsByPayoutForAllGames(SCOPE_DAILY, yesterday, today);

		LocalDate thisWeekStart = today.with(DayOfWeek.MONDAY);
		LocalDate previousWeekStart = thisWeekStart.minusWeeks(1);
		rebuildLeaderboardsByPayoutForAllGames(SCOPE_WEEKLY, previousWeekStart, thisWeekStart);

		LocalDate thisMonthStart = today.withDayOfMonth(1);
		LocalDate previousMonthStart = thisMonthStart.minusMonths(1);
		rebuildLeaderboardsByPayoutForAllGames(SCOPE_MONTHLY, previousMonthStart, thisMonthStart);
	}

	@Transactional
	public void rebuildDailyLeaderboardByPayout(String gameCode) {
		LocalDate today = LocalDate.now(BUSINESS_ZONE);
		rebuildLeaderboardByPayout(gameCode, SCOPE_DAILY, today, today.plusDays(1));
	}

	@Transactional
	public void rebuildLeaderboardByPayout(String gameCode, String scope, LocalDate periodStart,
			LocalDate periodEndExclusive) {
		Long gameId = jdbcTemplate.query("SELECT TOP 1 id FROM [" + CORE_DB + "].[game].[games] WHERE code = ?",
				rs -> rs.next() ? rs.getLong(1) : null, gameCode);
		if (gameId == null)
			throw new IllegalStateException("Không tìm thấy game " + gameCode + " trong Core DB");
		rebuildLeaderboardByPayoutForGameId(gameId, scope, periodStart, periodEndExclusive);
	}

	@Transactional
	public void rebuildLeaderboardsByPayoutForAllGames(String scope, LocalDate periodStart,
			LocalDate periodEndExclusive) {
		LocalDateTime from = toUtcStart(periodStart);
		LocalDateTime to = toUtcStart(periodEndExclusive);

		List<Long> gameIds = jdbcTemplate.queryForList("""
				    SELECT DISTINCT gr.game_id
				    FROM [CasinoSimPlatform_History].[game].[game_rounds] gr
				    INNER JOIN [CasinoSimPlatform_History].[game].[bets] b ON b.round_id = gr.id
				    INNER JOIN [CasinoSimPlatform_History].[game].[bet_items] bi ON bi.bet_id = b.id
				    INNER JOIN [CasinoSimPlatform_Core].[game].[games] g ON g.id = gr.game_id
				    WHERE b.placed_at >= ? AND b.placed_at < ?
				      AND ISNULL(b.status, N'') <> N'CANCELED'
				      AND CAST(ISNULL(bi.payout, 0) AS bigint) > CAST(ISNULL(bi.stake, 0) AS bigint)
				""", Long.class, java.sql.Timestamp.valueOf(from), java.sql.Timestamp.valueOf(to));

		for (Long gameId : gameIds) {
			if (gameId != null) {
				rebuildLeaderboardByPayoutForGameId(gameId, scope, periodStart, periodEndExclusive);
			}
		}
	}

	private void rebuildLeaderboardByPayoutForGameId(Long gameId, String scope, LocalDate periodStart,
			LocalDate periodEndExclusive) {
		Long leaderboardId = ensureLeaderboard(scope, gameId, periodStart, periodEndExclusive);
		if (leaderboardId == null) {
			throw new IllegalStateException("Không tạo được leaderboard cho game_id=" + gameId);
		}

		jdbcTemplate.update("DELETE FROM [" + CORE_DB + "].[game].[leaderboard_entries] WHERE leaderboard_id = ?",
				leaderboardId);

		LocalDateTime from = toUtcStart(periodStart);
		LocalDateTime to = toUtcStart(periodEndExclusive);

		jdbcTemplate.update("""
				    INSERT INTO [CasinoSimPlatform_Core].[game].[leaderboard_entries]
				    (leaderboard_id, user_id, score, rank)
				    SELECT ?, ranked.user_id, ranked.score, ranked.rank
				    FROM (
				        SELECT b.user_id,
				               SUM(CASE
				                       WHEN CAST(ISNULL(bi.payout, 0) AS bigint) > CAST(ISNULL(bi.stake, 0) AS bigint)
				                       THEN CAST(ISNULL(bi.payout, 0) AS bigint) - CAST(ISNULL(bi.stake, 0) AS bigint)
				                       ELSE 0
				                   END) AS score,
				               ROW_NUMBER() OVER (ORDER BY SUM(CASE
				                       WHEN CAST(ISNULL(bi.payout, 0) AS bigint) > CAST(ISNULL(bi.stake, 0) AS bigint)
				                       THEN CAST(ISNULL(bi.payout, 0) AS bigint) - CAST(ISNULL(bi.stake, 0) AS bigint)
				                       ELSE 0
				                   END) DESC, b.user_id ASC) AS rank
				        FROM [CasinoSimPlatform_History].[game].[bets] b
				        INNER JOIN [CasinoSimPlatform_History].[game].[bet_items] bi ON bi.bet_id = b.id
				        INNER JOIN [CasinoSimPlatform_History].[game].[game_rounds] gr ON gr.id = b.round_id
				        INNER JOIN [CasinoSimPlatform_Core].[core].[users] u ON u.id = b.user_id
				        WHERE gr.game_id = ?
				          AND ISNULL(b.status, N'') <> N'CANCELED'
				          AND b.placed_at >= ? AND b.placed_at < ?
				        GROUP BY b.user_id
				    ) ranked
				    WHERE ranked.score > 0
				""", leaderboardId, gameId, java.sql.Timestamp.valueOf(from), java.sql.Timestamp.valueOf(to));
	}

	private LocalDateTime toUtcStart(LocalDate businessDate) {
		return businessDate.atStartOfDay(BUSINESS_ZONE).withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
	}

	private Long ensureLeaderboard(String scope, Long gameId, LocalDate periodStart, LocalDate periodEnd) {
		Long leaderboardId = jdbcTemplate.query("SELECT TOP 1 id FROM [" + CORE_DB
				+ "].[game].[leaderboards] WHERE scope = ? AND game_id = ? AND period_start = ? AND period_end = ?",
				rs -> rs.next() ? rs.getLong(1) : null, scope, gameId, Date.valueOf(periodStart),
				Date.valueOf(periodEnd));

		if (leaderboardId != null)
			return leaderboardId;

		jdbcTemplate.update(
				"INSERT INTO [" + CORE_DB
						+ "].[game].[leaderboards] (scope, game_id, period_start, period_end) VALUES (?, ?, ?, ?)",
				scope, gameId, Date.valueOf(periodStart), Date.valueOf(periodEnd));

		return jdbcTemplate.query("SELECT TOP 1 id FROM [" + CORE_DB
				+ "].[game].[leaderboards] WHERE scope = ? AND game_id = ? AND period_start = ? AND period_end = ? ORDER BY id DESC",
				rs -> rs.next() ? rs.getLong(1) : null, scope, gameId, Date.valueOf(periodStart),
				Date.valueOf(periodEnd));
	}
	@Transactional(readOnly = true)
	public Map<String, Object> getLeaderboardApiResponse(
	        String scope,
	        String gameCode,
	        int limit,
	        Long currentUserId
	) {
	    String safeScope = normalizeLeaderboardScope(scope);
	    String safeGameCode = normalizeGameCode(gameCode);
	    int safeLimit = Math.max(1, Math.min(limit, 50));

	    LocalDate currentDate = LocalDate.now(BUSINESS_ZONE);

	    List<LeaderboardEntity> leaderboards =
	            leaderBoardRepository.findCurrentLeaderboard(
	                    safeScope,
	                    safeGameCode,
	                    currentDate,
	                    PageRequest.of(0, 1)
	            );

	    Map<String, Object> response = new LinkedHashMap<>();

	    response.put("ok", true);
	    response.put("scope", safeScope);
	    response.put("gameCode", safeGameCode);

	    /*
	     * Chưa có leaderboard của game trong kỳ hiện tại.
	     */
	    if (leaderboards.isEmpty()) {
	        response.put("leaderboardId", null);
	        response.put("gameName", null);
	        response.put("period", null);
	        response.put("rows", List.of());
	        response.put("myRank", null);

	        return response;
	    }

	    LeaderboardEntity leaderboard = leaderboards.get(0);

	    List<LeaderboardEntryRowDto> entries =
	            leaderboardEntryRepository.findTopRows(
	                    leaderboard.getId(),
	                    PageRequest.of(0, safeLimit)
	            );

	    List<Map<String, Object>> rows = new ArrayList<>();

	    for (LeaderboardEntryRowDto entry : entries) {
	        rows.add(
	                buildLeaderboardRow(
	                        entry,
	                        currentUserId
	                )
	        );
	    }

	    Map<String, Object> myRank = null;

	    if (currentUserId != null) {
	        Optional<LeaderboardEntryRowDto> currentUserEntry =
	                leaderboardEntryRepository.findUserRank(
	                        leaderboard.getId(),
	                        currentUserId
	                );

	        if (currentUserEntry.isPresent()) {
	            myRank = buildLeaderboardRow(
	                    currentUserEntry.get(),
	                    currentUserId
	            );
	        }
	    }

	    response.put("leaderboardId", leaderboard.getId());
	    response.put("gameId", leaderboard.getGame().getId());
	    response.put("gameName", leaderboard.getGame().getName());
	    response.put(
	            "period",
	            buildLeaderboardPeriod(leaderboard)
	    );
	    response.put("rows", rows);
	    response.put("myRank", myRank);

	    return response;
	}
	private String normalizeLeaderboardScope(String scope) {
	    String normalized = scope == null
	            ? ""
	            : scope.trim().toUpperCase(Locale.ROOT);

	    if (!SCOPE_WEEKLY.equals(normalized)
	            && !SCOPE_MONTHLY.equals(normalized)) {
	        throw new ResponseStatusException(
	                HttpStatus.BAD_REQUEST,
	                "scope chỉ chấp nhận WEEKLY hoặc MONTHLY"
	        );
	    }

	    return normalized;
	}

	private String normalizeGameCode(String gameCode) {
	    String normalized = gameCode == null
	            ? ""
	            : gameCode.trim().toUpperCase(Locale.ROOT);

	    if (normalized.isBlank()) {
	        throw new ResponseStatusException(
	                HttpStatus.BAD_REQUEST,
	                "gameCode không được để trống"
	        );
	    }

	    if (normalized.length() > 50) {
	        throw new ResponseStatusException(
	                HttpStatus.BAD_REQUEST,
	                "gameCode không hợp lệ"
	        );
	    }

	    return normalized;
	}

	private Map<String, Object> buildLeaderboardRow(
	        LeaderboardEntryRowDto entry,
	        Long currentUserId
	) {
	    Map<String, Object> row = new LinkedHashMap<>();

	    row.put("userId", entry.userId());
	    row.put(
	            "maskedUsername",
	            maskLeaderboardUsername(entry.username())
	    );
	    row.put("score", entry.score());
	    row.put("rank", entry.rank());
	    row.put(
	            "currentUser",
	            currentUserId != null
	                    && currentUserId.equals(entry.userId())
	    );

	    return row;
	}

	private Map<String, Object> buildLeaderboardPeriod(
	        LeaderboardEntity leaderboard
	) {
	    Map<String, Object> period = new LinkedHashMap<>();

	    LocalDate start = leaderboard.getPeriodStart();

	    /*
	     * Trong hàm rebuild của bạn, periodEnd đang lưu theo kiểu exclusive:
	     *
	     * tuần: weekStart.plusDays(7)
	     * tháng: monthStart.plusMonths(1)
	     *
	     * Vì vậy khi hiển thị phải trừ một ngày.
	     */
	    LocalDate displayEnd =
	            leaderboard.getPeriodEnd().minusDays(1);

	    DateTimeFormatter formatter =
	            DateTimeFormatter.ofPattern("dd/MM/yyyy");

	    period.put("start", start);
	    period.put("end", displayEnd);
	    period.put(
	            "text",
	            start.format(formatter)
	                    + " - "
	                    + displayEnd.format(formatter)
	    );

	    return period;
	}

	private String maskLeaderboardUsername(String username) {
	    if (username == null || username.isBlank()) {
	        return "Người chơi";
	    }

	    String value = username.trim();

	    if (value.length() == 1) {
	        return value + "***";
	    }

	    if (value.length() <= 4) {
	        return value.substring(0, 1)
	                + "***"
	                + value.substring(value.length() - 1);
	    }

	    return value.substring(0, 2)
	            + "***"
	            + value.substring(value.length() - 2);
	}
}