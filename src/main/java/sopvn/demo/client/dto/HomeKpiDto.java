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

    public Long getBetCountToday() { return betCountToday; }
    public void setBetCountToday(Long betCountToday) { this.betCountToday = betCountToday; }

    public Long getStakeSumToday() { return stakeSumToday; }
    public void setStakeSumToday(Long stakeSumToday) { this.stakeSumToday = stakeSumToday; }
}
