package sopvn.demo.game.dto.qc;

public record QcSpinRequest(
        long bet,
        boolean buyFeature
) {}