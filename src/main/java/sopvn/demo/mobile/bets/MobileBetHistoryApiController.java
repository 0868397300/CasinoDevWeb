package sopvn.demo.mobile.bets;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import sopvn.demo.client.service.BetHistoryRepository;
import sopvn.demo.client.viewmodel.BetHistoryRowVm;
import sopvn.demo.mobile.auth.MobileAuthException;
import sopvn.demo.mobile.auth.MobileAuthService;
import sopvn.demo.mobile.bets.dto.MobileBetGameResponse;
import sopvn.demo.mobile.bets.dto.MobileBetHistoryResponse;
import sopvn.demo.mobile.bets.dto.MobileBetProviderResponse;
import sopvn.demo.mobile.bets.dto.MobileBetRowResponse;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@RestController
@RequestMapping("/api/mobile/me/bets")
public class MobileBetHistoryApiController {
    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");

    private final MobileAuthService mobileAuthService;
    private final BetHistoryRepository betHistoryRepository;

    public MobileBetHistoryApiController(MobileAuthService mobileAuthService,
                                         BetHistoryRepository betHistoryRepository) {
        this.mobileAuthService = mobileAuthService;
        this.betHistoryRepository = betHistoryRepository;
    }

    @GetMapping
    public MobileBetHistoryResponse getMyBets(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam(defaultValue = "ALL") String period,
            @RequestParam(defaultValue = "") String dateFrom,
            @RequestParam(defaultValue = "") String dateTo,
            @RequestParam(required = false) Long providerId,
            @RequestParam(required = false) Long gameId,
            @RequestParam(defaultValue = "ALL") String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        MobileAuthService.AccessClaims claims = mobileAuthService.validateAccessToken(authorization);
        DateRange range = resolveRange(period, dateFrom, dateTo);

        long rawCount = betHistoryRepository.countBetHistory(
                claims.userId(), range.fromUtc(), range.toUtcExclusive(), null, providerId, null);
        int fetchSize = (int) Math.min(Math.max(rawCount, 1L), 10000L);
        List<BetHistoryRowVm> rawRows = betHistoryRepository.findBetHistory(
                claims.userId(), range.fromUtc(), range.toUtcExclusive(), null, providerId, null, 0, fetchSize);

        String normalizedStatus = status == null ? "ALL" : status.trim().toUpperCase(Locale.ROOT);
        List<BetHistoryRowVm> filtered = rawRows.stream()
                .filter(row -> gameId == null || row.gameId == gameId)
                .filter(row -> matchesStatus(row, normalizedStatus))
                .toList();

        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 50);
        long totalElements = filtered.size();
        int totalPages = totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / safeSize);
        int fromIndex = Math.min(safePage * safeSize, filtered.size());
        int toIndex = Math.min(fromIndex + safeSize, filtered.size());
        List<MobileBetRowResponse> entries = filtered.subList(fromIndex, toIndex).stream().map(row -> new MobileBetRowResponse(
                row.betId, row.roundNo, row.betStatus, statusLabel(row.betStatus), row.placedAt,
                row.totalStake, row.payout, row.profit, row.validStake,
                row.gameId, row.gameName, row.gameCode, row.providerId, row.providerName
        )).toList();

        // Always return metadata for the popup. If the catalog tables contain no data or synchronization fails,
        // supplement the metadata using the user's own betting records so the popup is not empty.
        Map<Long, MobileBetProviderResponse> providerMap = new LinkedHashMap<>();
        try {
            betHistoryRepository.listProvidersForBets().forEach(p ->
                    providerMap.put(p.id, new MobileBetProviderResponse(p.id, p.name)));
        } catch (Exception ignored) {
            // fallback below
        }
        for (BetHistoryRowVm row : rawRows) {
            if (row.providerId > 0 && row.providerName != null && !row.providerName.isBlank()) {
                providerMap.putIfAbsent(row.providerId,
                        new MobileBetProviderResponse(row.providerId, row.providerName));
            }
        }
        List<MobileBetProviderResponse> providers = new ArrayList<>(providerMap.values());

        Map<Long, MobileBetGameResponse> gameMap = new LinkedHashMap<>();
        try {
            betHistoryRepository.listGamesForBets().stream()
                    .filter(g -> providerId == null || g.providerId() == providerId)
                    .forEach(g -> gameMap.put(g.id(), new MobileBetGameResponse(
                            g.id(), g.name(), g.code(), g.providerId(), g.providerName())));
        } catch (Exception ignored) {
            // fallback below
        }
        for (BetHistoryRowVm row : rawRows) {
            if (row.gameId > 0 && row.gameName != null && !row.gameName.isBlank()
                    && (providerId == null || row.providerId == providerId)) {
                gameMap.putIfAbsent(row.gameId, new MobileBetGameResponse(
                        row.gameId, row.gameName, row.gameCode, row.providerId, row.providerName));
            }
        }
        List<MobileBetGameResponse> games = new ArrayList<>(gameMap.values());

        long totalStake = filtered.stream().mapToLong(row -> row.totalStake).sum();
        long totalPayout = filtered.stream().mapToLong(row -> row.payout).sum();
        return new MobileBetHistoryResponse(entries, providers, games, totalStake, totalPayout,
                totalPayout - totalStake, totalElements, safePage, safeSize, totalPages,
                totalPages == 0 || safePage >= totalPages - 1);
    }

    private boolean matchesStatus(BetHistoryRowVm row, String status) {
        return switch (status) {
            case "WON" -> row.profit > 0;
            case "LOST" -> row.profit < 0;
            case "PENDING" -> row.betStatus != null && SettleStatus.isPending(row.betStatus);
            case "CANCELLED" -> row.betStatus != null && SettleStatus.isCancelled(row.betStatus);
            default -> true;
        };
    }

    private String statusLabel(String status) {
        if (status == null) return "Unknown";
        String value = status.trim().toUpperCase(Locale.ROOT);
        if (SettleStatus.isPending(value)) return "Pending settlement";
        if (SettleStatus.isCancelled(value)) return "Cancelled";
        return "Settled";
    }

    private DateRange resolveRange(String period, String dateFrom, String dateTo) {
        LocalDate today = LocalDate.now(VIETNAM);
        String fromText = dateFrom == null ? "" : dateFrom.trim();
        String toText = dateTo == null ? "" : dateTo.trim();

        LocalDate from;
        LocalDate toInclusive;
        if (!fromText.isBlank() || !toText.isBlank()) {
            if (fromText.isBlank() || toText.isBlank()) {
                throw new IllegalArgumentException("Please select both the start date and end date.");
            }
            from = parseDate(fromText, "Start date");
            toInclusive = parseDate(toText, "End date");
            if (toInclusive.isBefore(from)) {
                throw new IllegalArgumentException("The end date cannot be earlier than the start date.");
            }
            if (toInclusive.isAfter(today)) {
                throw new IllegalArgumentException("The end date cannot be later than today.");
            }
        } else {
            String value = period == null ? "ALL" : period.trim().toUpperCase(Locale.ROOT);
            from = switch (value) {
                case "TODAY" -> today;
                case "YESTERDAY" -> today.minusDays(1);
                case "7D" -> today.minusDays(6);
                case "30D" -> today.minusDays(29);
                case "MONTH" -> today.withDayOfMonth(1);
                case "YEAR" -> today.withDayOfYear(1);
                default -> LocalDate.of(2000, 1, 1);
            };
            toInclusive = "YESTERDAY".equals(value) ? today.minusDays(1) : today;
        }

        LocalDateTime fromUtc = from.atStartOfDay(VIETNAM)
                .withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
        LocalDateTime toUtc = toInclusive.plusDays(1).atStartOfDay(VIETNAM)
                .withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
        return new DateRange(fromUtc, toUtc);
    }

    private LocalDate parseDate(String value, String fieldLabel) {
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException(fieldLabel + " must use the yyyy-MM-dd format.");
        }
    }

    private record DateRange(LocalDateTime fromUtc, LocalDateTime toUtcExclusive) {}

    private static final class SettleStatus {
        static boolean isPending(String value) {
            String v = value.trim().toUpperCase(Locale.ROOT);
            return v.equals("PENDING") || v.equals("OPEN") || v.equals("PLACED");
        }
        static boolean isCancelled(String value) {
            String v = value.trim().toUpperCase(Locale.ROOT);
            return v.equals("CANCELLED") || v.equals("CANCELED") || v.equals("VOID") || v.equals("REFUNDED");
        }
    }

    @ExceptionHandler(MobileAuthException.class)
    public ResponseEntity<Map<String, Object>> handleAuth(MobileAuthException ex) {
        return ResponseEntity.status(HttpStatus.valueOf(ex.getStatusCode()))
                .body(Map.of("status", ex.getStatusCode(), "message", ex.getMessage()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleUnexpected(Exception ex) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("status", 500, "message", "Unable to load betting history: " + ex.getMessage()));
    }
}