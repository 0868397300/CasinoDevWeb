package sopvn.demo.client.dto;

public class HomeKpiDto {
    private Long totalUsers;
    private Long roundsToday;
    private Long betCountToday;
    private Long stakeSumToday;

    public Long getTotalUsers() { return totalUsers; }
    public void setTotalUsers(Long totalUsers) { this.totalUsers = totalUsers; }

    public Long getRoundsToday() { return roundsToday; }
    public void setRoundsToday(Long roundsToday) { this.roundsToday = roundsToday; }

    // Backward-compatible aliases for older templates / view-models
    public Long getTodayRounds() { return roundsToday; }
    public void setTodayRounds(Long todayRounds) { this.roundsToday = todayRounds; }

    public Long getBetCountToday() { return betCountToday; }
    public void setBetCountToday(Long betCountToday) { this.betCountToday = betCountToday; }

    public Long getTodayBetCount() { return betCountToday; }
    public void setTodayBetCount(Long todayBetCount) { this.betCountToday = todayBetCount; }

    public Long getStakeSumToday() { return stakeSumToday; }
    public void setStakeSumToday(Long stakeSumToday) { this.stakeSumToday = stakeSumToday; }

    public Long getTodayStakeSum() { return stakeSumToday; }
    public void setTodayStakeSum(Long todayStakeSum) { this.stakeSumToday = todayStakeSum; }
}
