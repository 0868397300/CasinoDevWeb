package sopvn.demo.client.viewmodel;

import java.util.ArrayList;
import java.util.List;

public class VipTierVm {
    public long id;
    public String code;
    public String name;
    public long minPoints;
    public String benefitsJson;

    // derived for UI
    public String displayCode;
    public long minDeposit;
    public long minBet;

    public long withdrawDailyLimit;
    public double bonusRate;

    public String withdrawDailyLimitText;
    public String bonusRateText;
    public String minDepositText;
    public String minBetText;

    public List<String> benefits = new ArrayList<>();
}