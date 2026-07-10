package sopvn.demo.client.viewmodel;

import java.time.LocalDateTime;
import java.util.List;

public class VipCenterVm {
    public String currentVipName;
    public Long currentVipTierId;
    public String currentVipDisplayCode;

    public long vipPoints;
    public long totalDeposit;
    public long totalBet;

    public String nextVipName;
    public String nextVipDisplayCode;
    public long pointsToNext;
    public int progressPercent;
    public boolean maxTier;
    public int totalTierCount;
    public LocalDateTime updatedAt;

    public VipTierVm currentTier;
    public VipTierVm nextTier;

    public List<VipTierVm> tiers;
}