package sopvn.demo.gamedt.dto.plinko;

public record PlinkoDropRequest(
        long stake,
        int rows,
        String risk
) {
}