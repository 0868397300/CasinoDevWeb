package sopvn.demo.client.service;

import org.springframework.stereotype.Service;
import org.springframework.ui.Model;
import sopvn.demo.client.viewmodel.BetHistoryRowVm;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
public class BetHistoryService {

    private final BetHistoryRepository repo;

    public BetHistoryService(BetHistoryRepository repo) {
        this.repo = repo;
    }

    public void enrichModel(long userId, Model model) {
        String range = (String) model.getAttribute("bh_range");
        String fromStr = (String) model.getAttribute("bh_from");
        String toStr = (String) model.getAttribute("bh_to");
        String cat = (String) model.getAttribute("bh_cat");
        Long providerId = (Long) model.getAttribute("bh_provider");
        String q = (String) model.getAttribute("bh_q");

        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd");
        LocalDateTime from;
        LocalDateTime to;

        LocalDate today = LocalDate.now();
        if (range == null) range = "7d";

        switch (range) {
            case "yesterday" -> {
                LocalDate d = today.minusDays(1);
                from = d.atStartOfDay();
                to = d.plusDays(1).atStartOfDay();
            }
            case "7d" -> {
                from = today.minusDays(6).atStartOfDay();
                to = today.plusDays(1).atStartOfDay();
            }
            case "custom" -> {
                // Expect yyyy-MM-dd
                LocalDate fd = (fromStr == null || fromStr.isBlank()) ? today : LocalDate.parse(fromStr, fmt);
                LocalDate td = (toStr == null || toStr.isBlank()) ? today : LocalDate.parse(toStr, fmt);
                from = fd.atStartOfDay();
                to = td.plusDays(1).atStartOfDay();
            }
            default -> {
                // today
                from = today.atStartOfDay();
                to = today.plusDays(1).atStartOfDay();
            }
        }

        // Categories are from Core DB (game.game_categories)
        var categories = repo.listActiveCategories();
        model.addAttribute("betCategories", categories);

        // IMPORTANT: when cat is null/blank => show ALL categories (do not auto-pick)

        List<BetHistoryRowVm> rows = repo.findBetHistory(userId, from, to, cat, providerId, q, 200);
        model.addAttribute("betHistoryRows", rows);
        model.addAttribute("betProviders", repo.listProvidersForBets());

        // Totals (để hiển thị dòng "Tổng cộng" giống UI tham chiếu)
        long totalStake = 0;
        long totalPayout = 0;
        long totalValidStake = 0;
        long totalProfit = 0;
        if (rows != null) {
            for (BetHistoryRowVm r : rows) {
                totalStake += r.totalStake;
                totalPayout += r.payout;
                totalValidStake += r.validStake;
                totalProfit += r.profit;
            }
        }
        model.addAttribute("bh_totalStake", totalStake);
        model.addAttribute("bh_totalPayout", totalPayout);
        model.addAttribute("bh_totalValidStake", totalValidStake);
        model.addAttribute("bh_totalProfit", totalProfit);
        model.addAttribute("bh_rowCount", rows == null ? 0 : rows.size());
    }
}
