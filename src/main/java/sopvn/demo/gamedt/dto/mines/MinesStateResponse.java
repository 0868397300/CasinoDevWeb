package sopvn.demo.gamedt.dto.mines;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class MinesStateResponse {
    private long chipBalance;
    private boolean active;
    private boolean ended;
    private boolean lost;
    private long bet;
    private int mines;
    private int found;
    private int safeTotal;
    private BigDecimal multiplier = BigDecimal.ZERO;
    private long currentWin;
    private long nextWin;
    private List<Integer> opened = new ArrayList<>();
    private List<Integer> revealedBombs = new ArrayList<>();
    private List<Map<String, Object>> recentRounds = new ArrayList<>();
    private String message;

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

    public int getMines() { return mines; }
    public void setMines(int mines) { this.mines = mines; }

    public int getFound() { return found; }
    public void setFound(int found) { this.found = found; }

    public int getSafeTotal() { return safeTotal; }
    public void setSafeTotal(int safeTotal) { this.safeTotal = safeTotal; }

    public BigDecimal getMultiplier() { return multiplier; }
    public void setMultiplier(BigDecimal multiplier) { this.multiplier = multiplier; }

    public long getCurrentWin() { return currentWin; }
    public void setCurrentWin(long currentWin) { this.currentWin = currentWin; }

    public long getNextWin() { return nextWin; }
    public void setNextWin(long nextWin) { this.nextWin = nextWin; }

    public List<Integer> getOpened() { return opened; }
    public void setOpened(List<Integer> opened) { this.opened = opened; }

    public List<Integer> getRevealedBombs() { return revealedBombs; }
    public void setRevealedBombs(List<Integer> revealedBombs) { this.revealedBombs = revealedBombs; }

    public List<Map<String, Object>> getRecentRounds() { return recentRounds; }
    public void setRecentRounds(List<Map<String, Object>> recentRounds) { this.recentRounds = recentRounds; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
}