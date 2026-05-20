package sopvn.demo.gamedt.dto.mines;

public class MinesStartRequest {
    private long bet;
    private int mines;

    public long getBet() {
        return bet;
    }

    public void setBet(long bet) {
        this.bet = bet;
    }

    public int getMines() {
        return mines;
    }

    public void setMines(int mines) {
        this.mines = mines;
    }
}