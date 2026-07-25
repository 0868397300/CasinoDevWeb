package sopvn.demo.client.service;

import org.springframework.stereotype.Service;
import org.springframework.ui.Model;
import sopvn.demo.client.viewmodel.BetHistoryRowVm;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
public class BetHistoryService {

    private final BetHistoryRepository repo;

    public BetHistoryService(BetHistoryRepository repo) {
        this.repo = repo;
    }

    public void enrichModel(long userId, Model model) {
        Map<String, Object> attrs = model.asMap();

        String range = readString(attrs, "bh_range", "all");
        String fromStr = readString(attrs, "bh_from", null);
        String toStr = readString(attrs, "bh_to", null);
        String cat = readString(attrs, "bh_cat", null);
        String q = readString(attrs, "bh_q", null);
        Long providerId = readLong(attrs, "bh_provider");
        int page = normalizePage(readInt(attrs, "bh_page", 1));
        int size = normalizeSize(readInt(attrs, "bh_size", 20));

        DateRange dateRange = resolveDateRange(range, fromStr, toStr);

        long totalRows = repo.countBetHistory(
                userId,
                dateRange.from,
                dateRange.toExclusive,
                cat,
                providerId,
                q
        );

        int totalPages = totalRows <= 0 ? 1 : (int) Math.ceil(totalRows / (double) size);
        if (page > totalPages) {
            page = totalPages;
        }

        int offset = (page - 1) * size;

        List<BetHistoryRowVm> rows = repo.findBetHistory(
                userId,
                dateRange.from,
                dateRange.toExclusive,
                cat,
                providerId,
                q,
                offset,
                size
        );

        BetHistoryRepository.BetHistorySummary summary = repo.summarizeBetHistory(
                userId,
                dateRange.from,
                dateRange.toExclusive,
                cat,
                providerId,
                q
        );

        model.addAttribute("betCategories", repo.listActiveCategories());
        model.addAttribute("betProviders", repo.listProvidersForBets());
        model.addAttribute("betHistoryRows", rows);

        model.addAttribute("bh_totalStake", summary.totalStake);
        model.addAttribute("bh_totalPayout", summary.totalPayout);
        model.addAttribute("bh_totalValidStake", summary.totalValidStake);
        model.addAttribute("bh_totalProfit", summary.totalProfit);
        model.addAttribute("bh_rowCount", totalRows);

        model.addAttribute("bh_page", page);
        model.addAttribute("bh_size", size);
        model.addAttribute("bh_totalRows", totalRows);
        model.addAttribute("bh_totalPages", totalPages);
        model.addAttribute("bh_hasPrev", page > 1);
        model.addAttribute("bh_hasNext", page < totalPages);
        model.addAttribute("bh_pageStart", Math.max(1, page - 2));
        model.addAttribute("bh_pageEnd", Math.min(totalPages, page + 2));
        model.addAttribute("bh_fromRow", totalRows == 0 ? 0 : offset + 1L);
        model.addAttribute("bh_toRow", Math.min(totalRows, offset + rows.size()));
    }

    private DateRange resolveDateRange(String range, String fromStr, String toStr) {
        LocalDate today = LocalDate.now();
        LocalDate fromDate;
        LocalDate toDate;

        if ("yesterday".equalsIgnoreCase(range)) {
            fromDate = today.minusDays(1);
            toDate = fromDate;
        } else if ("7d".equalsIgnoreCase(range)) {
            fromDate = today.minusDays(6);
            toDate = today;
        } else if ("month".equalsIgnoreCase(range)) {
            fromDate = today.withDayOfMonth(1);
            toDate = today;
        } else if ("year".equalsIgnoreCase(range)) {
            fromDate = today.withDayOfYear(1);
            toDate = today;
        } else if ("custom".equalsIgnoreCase(range)) {
            fromDate = parseDate(fromStr, today.minusDays(6));
            toDate = parseDate(toStr, today);
        } else if ("all".equalsIgnoreCase(range)) {
            // Mốc an toàn bao phủ toàn bộ dữ liệu lịch sử của hệ thống.
            fromDate = LocalDate.of(2000, 1, 1);
            toDate = today;
        } else {
            fromDate = today;
            toDate = today;
        }

        if (fromDate.isAfter(toDate)) {
            LocalDate tmp = fromDate;
            fromDate = toDate;
            toDate = tmp;
        }

        DateRange dr = new DateRange();
        java.time.ZoneId vietnam = java.time.ZoneId.of("Asia/Ho_Chi_Minh");
        dr.from = fromDate.atStartOfDay(vietnam)
                .withZoneSameInstant(java.time.ZoneOffset.UTC).toLocalDateTime();
        dr.toExclusive = toDate.plusDays(1).atStartOfDay(vietnam)
                .withZoneSameInstant(java.time.ZoneOffset.UTC).toLocalDateTime();
        return dr;
    }

    private LocalDate parseDate(String text, LocalDate fallback) {
        if (text == null || text.isBlank()) {
            return fallback;
        }
        try {
            return LocalDate.parse(text.trim());
        } catch (Exception ex) {
            return fallback;
        }
    }

    private String readString(Map<String, Object> attrs, String key, String defaultValue) {
        Object value = attrs.get(key);
        return value == null ? defaultValue : String.valueOf(value);
    }

    private Long readLong(Map<String, Object> attrs, String key) {
        Object value = attrs.get(key);
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        try {
            String text = String.valueOf(value).trim();
            return text.isEmpty() ? null : Long.parseLong(text);
        } catch (Exception ex) {
            return null;
        }
    }

    private int readInt(Map<String, Object> attrs, String key, int defaultValue) {
        Object value = attrs.get(key);
        if (value == null) {
            return defaultValue;
        }
        if (value instanceof Number number) {
            return number.intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(value).trim());
        } catch (Exception ex) {
            return defaultValue;
        }
    }

    private int normalizePage(int page) {
        return Math.max(page, 1);
    }

    private int normalizeSize(int size) {
        if (size <= 0) {
            return 20;
        }
        return Math.min(size, 200);
    }

    private static class DateRange {
        private LocalDateTime from;
        private LocalDateTime toExclusive;
    }
}