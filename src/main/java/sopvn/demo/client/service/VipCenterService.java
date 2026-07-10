package sopvn.demo.client.service;

import org.springframework.stereotype.Service;
import sopvn.demo.client.viewmodel.VipCenterVm;
import sopvn.demo.client.viewmodel.VipTierVm;
import sopvn.demo.promo.repository.VipRepository;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class VipCenterService {

    private final VipRepository vipRepository;
    private final VipTierRepository tierRepository;

    public VipCenterService(VipRepository vipRepository, VipTierRepository tierRepository) {
        this.vipRepository = vipRepository;
        this.tierRepository = tierRepository;
    }

    public VipCenterVm build(long userId) {
        VipCenterVm vm = new VipCenterVm();

        vm.currentVipName = vipRepository.getVipTierName(userId);
        vm.currentVipTierId = vipRepository.getVipTierId(userId);

        Long pts = vipRepository.getVipPoints(userId);
        vm.vipPoints = pts == null ? 0L : pts;

        vm.totalDeposit = tierRepository.sumSuccessfulDeposits(userId);
        vm.totalBet = tierRepository.sumTotalBets(userId);

        List<VipTierVm> allTiers = new ArrayList<>(tierRepository.listVipTiers());
        allTiers.sort(Comparator.comparingLong(t -> t.minPoints));

        List<VipTierVm> vipStyleTiers = new ArrayList<>();
        for (VipTierVm t : allTiers) {
            if (isVipStyleCode(t.code)) {
                vipStyleTiers.add(t);
            }
        }

        List<VipTierVm> tiers = vipStyleTiers.isEmpty() ? allTiers : vipStyleTiers;

        for (int i = 0; i < tiers.size(); i++) {
            VipTierVm t = tiers.get(i);

            t.displayCode = toDisplayCode(t.code, i);

            long jsonMinDeposit = parseLongJson(t.benefitsJson, "minDeposit");
            long jsonMinBet = parseLongJson(t.benefitsJson, "minBet");
            long withdrawDailyLimit = parseLongJson(t.benefitsJson, "withdrawDailyLimit");
            double bonusRate = parseDoubleJson(t.benefitsJson, "bonusRate");

            if (jsonMinDeposit > 0) {
                t.minDeposit = jsonMinDeposit;
            }

            if (jsonMinBet > 0) {
                t.minBet = jsonMinBet;
            }

            if (t.minPoints <= 0) {
                t.minDeposit = 0L;
                t.minBet = 0L;
            } else {
                if (t.minDeposit <= 0) {
                    t.minDeposit = t.minPoints * 1_000L;
                }

                if (t.minBet <= 0) {
                    t.minBet = t.minPoints * 200L;
                }
            }

            t.withdrawDailyLimit = withdrawDailyLimit;
            t.bonusRate = bonusRate;

            t.withdrawDailyLimitText = withdrawDailyLimit > 0
                    ? formatNumber(withdrawDailyLimit) + " CHIP/ngày"
                    : "Không giới hạn riêng";

            t.bonusRateText = formatPercent(bonusRate);

            t.minDepositText = t.minDeposit > 0
                    ? formatNumber(t.minDeposit) + "đ"
                    : "Không yêu cầu";

            t.minBetText = t.minBet > 0
                    ? formatNumber(t.minBet) + " CHIP"
                    : "Không yêu cầu";

            t.benefits.clear();
            t.benefits.add("Hạn mức rút mỗi ngày: " + t.withdrawDailyLimitText);
            t.benefits.add("Tỷ lệ bonus VIP: " + t.bonusRateText);
            t.benefits.add("Nạp tối thiểu: " + t.minDepositText);
            t.benefits.add("Cược tối thiểu: " + t.minBetText);
        }

        if (!containsTierId(tiers, vm.currentVipTierId)) {
            vm.currentVipTierId = detectCurrentTierId(tiers, vm.vipPoints, vm.totalDeposit, vm.totalBet);
        }

        VipTierVm currentTier = findTierById(tiers, vm.currentVipTierId);

        if (currentTier == null) {
            currentTier = findTierByPoints(tiers, vm.vipPoints);
        }

        if (currentTier == null && !tiers.isEmpty()) {
            currentTier = tiers.get(0);
        }

        if (currentTier != null) {
            vm.currentTier = currentTier;
            vm.currentVipTierId = currentTier.id;
            vm.currentVipName = currentTier.name;
            vm.currentVipDisplayCode = currentTier.displayCode;
        }

        vm.nextTier = findNextTier(tiers, currentTier, vm.vipPoints);

        if (vm.nextTier == null) {
            vm.maxTier = true;
            vm.pointsToNext = 0L;
            vm.progressPercent = 100;
            vm.nextVipName = "Cấp cao nhất";
            vm.nextVipDisplayCode = "MAX";
        } else {
            vm.maxTier = false;
            vm.nextVipName = vm.nextTier.name;
            vm.nextVipDisplayCode = vm.nextTier.displayCode;

            long currentMin = currentTier == null ? 0L : currentTier.minPoints;
            long nextMin = vm.nextTier.minPoints;
            long range = Math.max(1L, nextMin - currentMin);
            long gained = Math.max(0L, vm.vipPoints - currentMin);

            vm.pointsToNext = Math.max(0L, nextMin - vm.vipPoints);
            vm.progressPercent = (int) Math.max(0, Math.min(100, (gained * 100L) / range));
        }

        vm.totalTierCount = tiers.size();
        vm.tiers = rotateCurrentFirst(tiers, vm.currentVipTierId);

        return vm;
    }

    private boolean containsTierId(List<VipTierVm> tiers, Long tierId) {
        if (tierId == null) {
            return false;
        }

        for (VipTierVm t : tiers) {
            if (t.id == tierId.longValue()) {
                return true;
            }
        }

        return false;
    }

    private VipTierVm findTierById(List<VipTierVm> tiers, Long tierId) {
        if (tierId == null) {
            return null;
        }

        for (VipTierVm t : tiers) {
            if (t.id == tierId.longValue()) {
                return t;
            }
        }

        return null;
    }

    private VipTierVm findTierByPoints(List<VipTierVm> tiers, long vipPoints) {
        VipTierVm result = null;

        for (VipTierVm t : tiers) {
            if (vipPoints >= t.minPoints) {
                result = t;
            }
        }

        return result;
    }

    private VipTierVm findNextTier(List<VipTierVm> tiers, VipTierVm currentTier, long vipPoints) {
        for (VipTierVm t : tiers) {
            if (t.minPoints > vipPoints) {
                return t;
            }
        }

        return null;
    }

    private Long detectCurrentTierId(List<VipTierVm> tiers, long vipPoints, long totalDeposit, long totalBet) {
        Long currentId = null;

        for (VipTierVm t : tiers) {
            boolean okPoints = vipPoints >= t.minPoints;
            boolean okDeposit = totalDeposit >= t.minDeposit;
            boolean okBet = totalBet >= t.minBet;

            if (okPoints && okDeposit && okBet) {
                currentId = t.id;
            }
        }

        return currentId;
    }

    private List<VipTierVm> rotateCurrentFirst(List<VipTierVm> tiers, Long currentTierId) {
        if (tiers == null || tiers.isEmpty() || currentTierId == null) {
            return tiers;
        }

        int currentIndex = -1;

        for (int i = 0; i < tiers.size(); i++) {
            if (tiers.get(i).id == currentTierId.longValue()) {
                currentIndex = i;
                break;
            }
        }

        if (currentIndex <= 0) {
            return tiers;
        }

        List<VipTierVm> out = new ArrayList<>();
        out.addAll(tiers.subList(currentIndex, tiers.size()));
        out.addAll(tiers.subList(0, currentIndex));

        return out;
    }

    private boolean isVipStyleCode(String code) {
        return code != null && code.trim().toUpperCase(Locale.ROOT).matches("VIP\\d+");
    }

    private String toDisplayCode(String code, int fallbackIndex) {
        if (code == null || code.isBlank()) {
            return "VIP" + fallbackIndex;
        }

        String normalized = code.trim().toUpperCase(Locale.ROOT);
        Matcher m = Pattern.compile("VIP\\s*(\\d+)").matcher(normalized);

        if (m.find()) {
            return "VIP" + m.group(1);
        }

        return "VIP" + fallbackIndex;
    }

    private long parseLongJson(String json, String key) {
        if (json == null || json.isBlank()) {
            return 0L;
        }

        Pattern p = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*([0-9]+)", Pattern.CASE_INSENSITIVE);
        Matcher m = p.matcher(json);

        if (m.find()) {
            try {
                return Long.parseLong(m.group(1));
            } catch (Exception ignored) {
                return 0L;
            }
        }

        return 0L;
    }

    private double parseDoubleJson(String json, String key) {
        if (json == null || json.isBlank()) {
            return 0.0;
        }

        Pattern p = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*([0-9]+(?:\\.[0-9]+)?)", Pattern.CASE_INSENSITIVE);
        Matcher m = p.matcher(json);

        if (m.find()) {
            try {
                return Double.parseDouble(m.group(1));
            } catch (Exception ignored) {
                return 0.0;
            }
        }

        return 0.0;
    }

    private String formatNumber(long value) {
        return String.format(Locale.US, "%,d", value).replace(',', '.');
    }

    private String formatPercent(double value) {
        double percent = value;

        if (percent > 0 && percent < 1) {
            percent = percent * 100.0;
        }

        if (percent == Math.floor(percent)) {
            return String.format(Locale.US, "%.0f%%", percent);
        }

        return String.format(Locale.US, "%.2f%%", percent);
    }
}