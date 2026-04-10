package sopvn.demo.promo.dto;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * DTO cho admin xem tiến độ mission của từng user.
 * Query JOIN mission_progress + users — không dùng entity để tránh lazy load.
 */
public class MissionProgressDto {

    private Long   progressId;
    private Long   userId;
    private String username;
    private String email;
    private String progressJson;
    private String status;        // IN_PROGRESS / COMPLETED / CLAIMED
    private String updatedAt;

    // Parsed từ progressJson để hiển thị đẹp hơn
    private String progressDisplay; // vd: "7 / 10 ván"

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    public MissionProgressDto() {}

    public MissionProgressDto(Long progressId, Long userId, String username, String email,
                               String progressJson, String status, LocalDateTime updatedAt) {
        this.progressId   = progressId;
        this.userId       = userId;
        this.username     = username;
        this.email        = email;
        this.progressJson = progressJson;
        this.status       = status;
        this.updatedAt    = updatedAt != null ? updatedAt.format(FMT) : "";
    }

    // Getters & setters
    public Long   getProgressId()   { return progressId; }
    public Long   getUserId()       { return userId; }
    public String getUsername()     { return username; }
    public String getEmail()        { return email; }
    public String getProgressJson() { return progressJson; }
    public String getStatus()       { return status; }
    public String getUpdatedAt()    { return updatedAt; }
    public String getProgressDisplay() { return progressDisplay; }
    public void   setProgressDisplay(String v) { this.progressDisplay = v; }
}