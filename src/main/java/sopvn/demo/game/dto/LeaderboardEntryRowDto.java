package sopvn.demo.game.dto;

public record LeaderboardEntryRowDto(
        Long userId,
        String username,
        Long score,
        Integer rank
) {
}