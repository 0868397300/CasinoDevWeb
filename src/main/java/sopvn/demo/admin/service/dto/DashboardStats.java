package sopvn.demo.admin.service.dto;

public class DashboardStats {
    private long totalUsers;
    private long totalWallets;
    private long totalGames;
    private long totalRounds;
    private long depositsCount;
    private long withdrawalsCount;

    private long roundsToday;
    private double betSumToday;

    // getters/setters
    public long getTotalUsers() { return totalUsers; }
    public void setTotalUsers(long totalUsers) { this.totalUsers = totalUsers; }

    public long getTotalWallets() { return totalWallets; }
    public void setTotalWallets(long totalWallets) { this.totalWallets = totalWallets; }

    public long getTotalGames() { return totalGames; }
    public void setTotalGames(long totalGames) { this.totalGames = totalGames; }

    public long getTotalRounds() { return totalRounds; }
    public void setTotalRounds(long totalRounds) { this.totalRounds = totalRounds; }

    public long getDepositsCount() { return depositsCount; }
    public void setDepositsCount(long depositsCount) { this.depositsCount = depositsCount; }

    public long getWithdrawalsCount() { return withdrawalsCount; }
    public void setWithdrawalsCount(long withdrawalsCount) { this.withdrawalsCount = withdrawalsCount; }

    public long getRoundsToday() { return roundsToday; }
    public void setRoundsToday(long roundsToday) { this.roundsToday = roundsToday; }

    public double getBetSumToday() { return betSumToday; }
    public void setBetSumToday(double betSumToday) { this.betSumToday = betSumToday; }
}
