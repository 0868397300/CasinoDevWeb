package sopvn.demo.client.viewmodel;

import java.time.LocalDateTime;
import java.util.UUID;

public class UserDeviceRowVm {

    private final UUID id;
    private final String platform;
    private final String platformLabel;
    private final String platformIcon;
    private final String platformClass;
    private final String deviceName;
    private final String fingerprintShort;
    private final LocalDateTime lastSeenAt;
    private final LocalDateTime createdAt;
    private final boolean currentDevice;
    private final long activeTokenCount;
    private final boolean active;

    public UserDeviceRowVm(UUID id,
                           String platform,
                           String platformLabel,
                           String platformIcon,
                           String platformClass,
                           String deviceName,
                           String fingerprintShort,
                           LocalDateTime lastSeenAt,
                           LocalDateTime createdAt,
                           boolean currentDevice,
                           long activeTokenCount) {
        this.id = id;
        this.platform = platform;
        this.platformLabel = platformLabel;
        this.platformIcon = platformIcon;
        this.platformClass = platformClass;
        this.deviceName = deviceName;
        this.fingerprintShort = fingerprintShort;
        this.lastSeenAt = lastSeenAt;
        this.createdAt = createdAt;
        this.currentDevice = currentDevice;
        this.activeTokenCount = activeTokenCount;
        this.active = currentDevice || activeTokenCount > 0;
    }

    public UUID getId() {
        return id;
    }

    public String getPlatform() {
        return platform;
    }

    public String getPlatformLabel() {
        return platformLabel;
    }

    public String getPlatformIcon() {
        return platformIcon;
    }

    public String getPlatformClass() {
        return platformClass;
    }

    public String getDeviceName() {
        return deviceName;
    }

    public String getFingerprintShort() {
        return fingerprintShort;
    }

    public LocalDateTime getLastSeenAt() {
        return lastSeenAt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public boolean isCurrentDevice() {
        return currentDevice;
    }

    public long getActiveTokenCount() {
        return activeTokenCount;
    }

    public boolean isActive() {
        return active;
    }
}