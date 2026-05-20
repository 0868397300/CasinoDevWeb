package sopvn.demo.client.viewmodel;

import java.time.LocalDateTime;

public class SecurityEventRowVm {
    private final Long id;
    private final String type;
    private final String typeLabel;
    private final String typeClass;
    private final String ip;
    private final String device;
    private final String userAgent;
    private final LocalDateTime createdAt;

    public SecurityEventRowVm(Long id,
                              String type,
                              String typeLabel,
                              String typeClass,
                              String ip,
                              String device,
                              String userAgent,
                              LocalDateTime createdAt) {
        this.id = id;
        this.type = type;
        this.typeLabel = typeLabel;
        this.typeClass = typeClass;
        this.ip = ip;
        this.device = device;
        this.userAgent = userAgent;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public String getType() { return type; }
    public String getTypeLabel() { return typeLabel; }
    public String getTypeClass() { return typeClass; }
    public String getIp() { return ip; }
    public String getDevice() { return device; }
    public String getUserAgent() { return userAgent; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}