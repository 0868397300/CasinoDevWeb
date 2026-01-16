package sopvn.demo.admin.service;

import sopvn.demo.admin.repository.DashboardRepository;
import sopvn.demo.admin.service.dto.*;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
public class DashboardService {

    private final DashboardRepository repo;

    public DashboardService(DashboardRepository repo) {
        this.repo = repo;
    }

    public DashboardStats getStats() {
        Map<String, Object> m = repo.loadStats();

        DashboardStats s = new DashboardStats();
        s.setTotalUsers(((Number)m.getOrDefault("totalUsers", 0)).longValue());
        s.setTotalWallets(((Number)m.getOrDefault("totalWallets", 0)).longValue());
        s.setTotalGames(((Number)m.getOrDefault("totalGames", 0)).longValue());
        s.setTotalRounds(((Number)m.getOrDefault("totalRounds", 0)).longValue());
        s.setDepositsCount(((Number)m.getOrDefault("depositsCount", 0)).longValue());
        s.setWithdrawalsCount(((Number)m.getOrDefault("withdrawalsCount", 0)).longValue());

        s.setRoundsToday(((Number)m.getOrDefault("roundsToday", 0)).longValue());
        s.setBetSumToday(((Number)m.getOrDefault("betSumToday", 0)).doubleValue());
        return s;
    }

    public List<Map<String, Object>> getRecentActivities() {
        return repo.recentActivities();
    }
}
