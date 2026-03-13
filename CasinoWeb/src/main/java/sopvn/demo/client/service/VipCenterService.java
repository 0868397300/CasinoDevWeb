package sopvn.demo.client.service;

import org.springframework.stereotype.Service;
import sopvn.demo.client.viewmodel.VipCenterVm;
import sopvn.demo.client.viewmodel.VipTierVm;
import sopvn.demo.promo.repository.VipRepository;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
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

        // Nếu DB đã có VIP0..VIP10 thì chỉ lấy nhóm này, bỏ BRONZE/SILVER/GOLD cũ
        List<VipTierVm> vipStyleTiers = new ArrayList<>();
        for (VipTierVm t : allTiers) {
            if (isVipStyleCode(t.code)) {
                vipStyleTiers.add(t);
            }
        }

        List<VipTierVm> tiers = vipStyleTiers.isEmpty() ? allTiers : vipStyleTiers;

        // Chuẩn hóa displayCode + ngưỡng
        for (int i = 0; i < tiers.size(); i++) {
            VipTierVm t = tiers.get(i);

            t.displayCode = toDisplayCode(t.code, i);

            long jsonMinDeposit = parseLongJson(t.benefitsJson, "minDeposit");
            long jsonMinBet = parseLongJson(t.benefitsJson, "minBet");

            if (jsonMinDeposit > 0) {
                t.minDeposit = jsonMinDeposit;
            }
            if (jsonMinBet > 0) {
                t.minBet = jsonMinBet;
            }

            // Fallback an toàn:
            // VIP0 => 0 / 0 để không bị hiển thị ảo
            // VIP khác => nếu DB chưa có minDeposit/minBet thì suy ra từ min_points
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
        }

        // Nếu currentVipTierId trong user_vip không khớp nhóm VIP đang hiển thị thì tự tính lại
        if (!containsTierId(tiers, vm.currentVipTierId)) {
            vm.currentVipTierId = detectCurrentTierId(tiers, vm.vipPoints, vm.totalDeposit, vm.totalBet);
        }

        VipTierVm currentTier = findTierById(tiers, vm.currentVipTierId);
        if (currentTier != null) {
            vm.currentVipTierId = currentTier.id;
            vm.currentVipName = currentTier.name;
            vm.currentVipDisplayCode = currentTier.displayCode;
        } else if (!tiers.isEmpty()) {
            vm.currentVipTierId = tiers.get(0).id;
            vm.currentVipName = tiers.get(0).name;
            vm.currentVipDisplayCode = tiers.get(0).displayCode;
        }

        // Đưa VIP hiện tại lên đầu để vào trang là thấy trước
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
        return code != null && code.trim().toUpperCase().matches("VIP\\d+");
    }

    private String toDisplayCode(String code, int fallbackIndex) {
        if (code == null || code.isBlank()) {
            return "VIP" + fallbackIndex;
        }

        String normalized = code.trim().toUpperCase();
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
}