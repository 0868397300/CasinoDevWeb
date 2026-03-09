package sopvn.demo.client.service;


import org.springframework.stereotype.Service;
import sopvn.demo.client.viewmodel.VipCenterVm;
import sopvn.demo.client.viewmodel.VipTierVm;
import sopvn.demo.promo.repository.VipRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

@Service
public class VipCenterService {

    private final VipRepository vipRepository;
    private final VipTierRepository tierRepository;
    private final ObjectMapper mapper = new ObjectMapper();

    public VipCenterService(VipRepository vipRepository, VipTierRepository tierRepository) {
        this.vipRepository = vipRepository;
        this.tierRepository = tierRepository;
    }

    public VipCenterVm build(long userId) {
        VipCenterVm vm = new VipCenterVm();
        vm.currentVipName = vipRepository.getVipTierName(userId);
        vm.currentVipTierId = vipRepository.getVipTierId(userId);
        Long pts = vipRepository.getVipPoints(userId);
        vm.vipPoints = pts == null ? 0 : pts;

        vm.totalDeposit = tierRepository.sumSuccessfulDeposits(userId);
        vm.totalBet = tierRepository.sumTotalBets(userId);

        List<VipTierVm> tiers = tierRepository.listVipTiers();
        // Compute display targets per tier from benefits_json if present.
        int idx = 0;
        for (VipTierVm t : tiers) {
            t.displayCode = "VIP" + idx;
            idx++;
            if (t.benefitsJson != null && !t.benefitsJson.isBlank()) {
                try {
                    JsonNode root = mapper.readTree(t.benefitsJson);
                    if (root.has("minDeposit")) t.minDeposit = root.get("minDeposit").asLong();
                    if (root.has("minBet")) t.minBet = root.get("minBet").asLong();
                } catch (Exception ignored) {
                }
            }
            // Fallback if DB doesn't have minDeposit/minBet
            if (t.minDeposit <= 0) {
                t.minDeposit = Math.max(1_000_000L, t.minPoints * 1_000L);
            }
            if (t.minBet <= 0) {
                t.minBet = Math.max(200_000L, t.minPoints * 200L);
            }
        }
        vm.tiers = tiers;

        // Resolve current display code (VIP0..VIPn) for UI highlight
        if (vm.currentVipTierId != null) {
            for (VipTierVm t : tiers) {
                if (t.id == vm.currentVipTierId) {
                    vm.currentVipDisplayCode = t.displayCode;
                    break;
                }
            }
        }

        return vm;
    }
}
