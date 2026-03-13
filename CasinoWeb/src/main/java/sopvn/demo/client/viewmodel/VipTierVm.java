package sopvn.demo.client.viewmodel;

public class VipTierVm {
    public long id;
    public String code;
    public String name;
    public long minPoints;
    public String benefitsJson;

    // derived for UI
    public String displayCode; // VIP0..VIPn
    public long minDeposit;
    public long minBet;
}
