package sopvn.demo.gamedt.dto.jewel;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class JewelStateResponse {
    private long chipBalance;
    private boolean active;
    private boolean ended;
    private boolean lost;
    private long bet;
    private int clicks;
    private BigDecimal multiplier = BigDecimal.ONE;
    private long currentWin;
    private double breakChance;
    private List<Map<String, Object>> recentRounds = new ArrayList<>();
    private String message;
    private Map<String, Object> ruleConfig = Map.of();

    public long getChipBalance() { return chipBalance; }
    public void setChipBalance(long chipBalance) { this.chipBalance = chipBalance; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    public boolean isEnded() { return ended; }
    public void setEnded(boolean ended) { this.ended = ended; }

    public boolean isLost() { return lost; }
    public void setLost(boolean lost) { this.lost = lost; }

    public long getBet() { return bet; }
    public void setBet(long bet) { this.bet = bet; }

    public int getClicks() { return clicks; }
    public void setClicks(int clicks) { this.clicks = clicks; }

    public BigDecimal getMultiplier() { return multiplier; }
    public void setMultiplier(BigDecimal multiplier) { this.multiplier = multiplier; }

    public long getCurrentWin() { return currentWin; }
    public void setCurrentWin(long currentWin) { this.currentWin = currentWin; }

    public double getBreakChance() { return breakChance; }
    public void setBreakChance(double breakChance) { this.breakChance = breakChance; }

    public List<Map<String, Object>> getRecentRounds() { return recentRounds; }
    public void setRecentRounds(List<Map<String, Object>> recentRounds) { this.recentRounds = recentRounds; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public Map<String, Object> getRuleConfig() { return ruleConfig; }
    public void setRuleConfig(Map<String, Object> ruleConfig) { this.ruleConfig = ruleConfig == null ? Map.of() : ruleConfig; }
}