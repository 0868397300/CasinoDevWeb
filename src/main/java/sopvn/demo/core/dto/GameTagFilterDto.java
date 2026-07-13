package sopvn.demo.core.dto;

public class GameTagFilterDto {
    private Long id;
    private String code;
    private String name;
    private long gameCount;

    public GameTagFilterDto() {
    }

    public GameTagFilterDto(Long id, String code, String name, long gameCount) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.gameCount = gameCount;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public long getGameCount() {
        return gameCount;
    }

    public void setGameCount(long gameCount) {
        this.gameCount = gameCount;
    }
}
