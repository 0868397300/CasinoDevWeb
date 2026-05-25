package sopvn.demo.client.viewmodel;

import java.util.List;

public class UserDevicesVm {

    private final List<UserDeviceRowVm> rows;
    private final long totalCount;
    private final long webCount;
    private final long androidCount;
    private final long iosCount;
    private final long otherCount;

    public UserDevicesVm(List<UserDeviceRowVm> rows,
                         long totalCount,
                         long webCount,
                         long androidCount,
                         long iosCount,
                         long otherCount) {
        this.rows = rows;
        this.totalCount = totalCount;
        this.webCount = webCount;
        this.androidCount = androidCount;
        this.iosCount = iosCount;
        this.otherCount = otherCount;
    }

    public List<UserDeviceRowVm> getRows() {
        return rows;
    }

    public long getTotalCount() {
        return totalCount;
    }

    public long getWebCount() {
        return webCount;
    }

    public long getAndroidCount() {
        return androidCount;
    }

    public long getIosCount() {
        return iosCount;
    }

    public long getOtherCount() {
        return otherCount;
    }
}