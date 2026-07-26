package sopvn.demo.promo.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import sopvn.demo.promo.dto.MissionProgressDto;
import sopvn.demo.promo.dto.PromotionPreviewDto;
import sopvn.demo.promo.dto.PromotionRuleDto;
import sopvn.demo.promo.entity.*;
import sopvn.demo.promo.repository.*;
import sopvn.demo.wallet.entity.WalletEntity;
import sopvn.demo.wallet.entity.WalletLedgerEntryEntity;
import sopvn.demo.wallet.repository.WalletLedgerEntryRepository;
import sopvn.demo.wallet.repository.WalletRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class AdminPromotionService {

    private static final String PROMO_IMAGE_UPLOAD_DIR   = "uploads/admin/images/promo";
    private static final String PROMO_IMAGE_URL_PREFIX    = "/uploads/admin/images/promo/";
    private static final String MISSION_IMAGE_UPLOAD_DIR  = "uploads/admin/images/promo/mission";
    private static final String MISSION_IMAGE_URL_PREFIX  = "/uploads/admin/images/promo/mission/";
    private static final List<String> ALLOWED_EXTS = List.of(".jpg", ".jpeg", ".png", ".webp", ".gif");

    @Autowired private PromotionRepository      promotionRepository;
    @Autowired private PromotionRuleRepository  promotionRuleRepository;
    @Autowired private PromotionClaimRepository claimRepository;
    @Autowired private MissionRepository        missionRepository;
    @Autowired private PromoVipTierRepository   vipTierRepository;
    @Autowired private UserVipRepository        userVipRepository;
    @Autowired private WalletRepository         walletRepository;
    @Autowired private WalletLedgerEntryRepository walletLedgerEntryRepository;
    @Autowired private sopvn.demo.client.service.VipTierRepository vipTierClientRepository;

    @PersistenceContext
    private EntityManager entityManager;

    private final ObjectMapper objectMapper = new ObjectMapper();

    // ─── 1. Promotions ───────────────────────────────────────────────────────

    public Page<PromotionEntity> getPromotions(String keyword, Boolean isActive, Pageable pageable) {
        return promotionRepository.searchPromotions(keyword, isActive, pageable);
    }

    public PromotionEntity getPromotionById(Long id) {
        return promotionRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Promotion not found: #" + id));
    }

    public Map<String, Long> getPromotionStats() {
        Map<String, Long> stats = new LinkedHashMap<>();
        Long chipToday = claimRepository.sumChipGrantedToday();
        stats.put("totalActive",      promotionRepository.countByIsActive(true));
        stats.put("totalInactive",    promotionRepository.countByIsActive(false));
        stats.put("currentlyRunning", promotionRepository.countCurrentlyRunning());
        stats.put("claimsToday",      claimRepository.countClaimsToday());
        stats.put("chipGrantedToday", chipToday != null ? chipToday : 0L);
        return stats;
    }

    @Transactional
    public void createPromotion(String code, String name, String description,
                                MultipartFile thumbnailFile, MultipartFile bannerFile,
                                LocalDateTime startAt, LocalDateTime endAt) throws IOException {
        if (promotionRepository.existsByCodeIgnoreCase(code.trim()))
            throw new RuntimeException("Promotion code '" + code.toUpperCase() + "' already exists.");
        if (promotionRepository.existsByNameIgnoreCase(name.trim()))
            throw new RuntimeException("Promotion name '" + name + "' is already in use. Please choose another name.");
        validateDates(startAt, endAt);

        PromotionEntity p = new PromotionEntity();
        p.setCode(code.trim().toUpperCase());
        p.setName(name.trim());
        p.setDescription(description);
        p.setThumbnailUrl(saveImage(thumbnailFile, PROMO_IMAGE_UPLOAD_DIR, PROMO_IMAGE_URL_PREFIX));
        p.setBannerUrl(saveImage(bannerFile, PROMO_IMAGE_UPLOAD_DIR, PROMO_IMAGE_URL_PREFIX));
        p.setStartAt(startAt);
        p.setEndAt(endAt);
        p.setIsActive(computeIsActive(endAt));
        promotionRepository.save(p);

        // CASHBACK_WEEKLY is a system-style promotion. Create its loss-based
        // rule together with the promotion so the player Cashback tab can work
        // immediately without a hidden/manual JSON step.
        if ("CASHBACK_WEEKLY".equalsIgnoreCase(p.getCode())) {
            PromotionRuleEntity cashbackRule = new PromotionRuleEntity();
            cashbackRule.setPromotion(p);
            cashbackRule.setRuleType("LOSS_REBATE");
            cashbackRule.setParamsJson("{\"cashbackPercent\":1,\"minTurnoverChip\":100,"
                    + "\"minLossChip\":1,\"maxRewardChip\":10000}");
            cashbackRule.setMaxClaimsPerUser(0);
            promotionRuleRepository.save(cashbackRule);
        }
    }

    @Transactional
    public void updatePromotion(Long id, String name, String description,
                                MultipartFile thumbnailFile, MultipartFile bannerFile,
                                LocalDateTime startAt, LocalDateTime endAt) throws IOException {
        PromotionEntity p = getPromotionById(id);
        if (promotionRepository.existsByNameIgnoreCaseAndIdNot(name.trim(), id))
            throw new RuntimeException("Name '" + name + "' is already in use by another promotion.");
        validateDates(startAt, endAt);

        p.setName(name.trim()); p.setDescription(description);
        p.setStartAt(startAt); p.setEndAt(endAt);
        p.setIsActive(!endAt.isBefore(LocalDateTime.now()));

        String newThumb = saveImage(thumbnailFile, PROMO_IMAGE_UPLOAD_DIR, PROMO_IMAGE_URL_PREFIX);
        if (newThumb != null) { deleteImageFile(p.getThumbnailUrl()); p.setThumbnailUrl(newThumb); }
        String newBanner = saveImage(bannerFile, PROMO_IMAGE_UPLOAD_DIR, PROMO_IMAGE_URL_PREFIX);
        if (newBanner != null) { deleteImageFile(p.getBannerUrl()); p.setBannerUrl(newBanner); }
        promotionRepository.save(p);
    }

    @Transactional
    public void togglePromotion(Long id) {
        PromotionEntity p = getPromotionById(id);
        if (!Boolean.TRUE.equals(p.getIsActive()) && p.getEndAt().isBefore(LocalDateTime.now()))
            throw new RuntimeException("Cannot activate an expired promotion. Please update the end date first.");
        p.setIsActive(!Boolean.TRUE.equals(p.getIsActive()));
        promotionRepository.save(p);
    }

    public PromotionPreviewDto getPreviewData(Long id) {
        PromotionEntity p = getPromotionById(id);
        List<PromotionRuleEntity> rules = promotionRuleRepository.findByPromotion_IdOrderByIdAsc(id);
        String ruleType = null; long minAmount = 0; long bonusChip = 0; int maxClaims = 1;
        if (!rules.isEmpty()) {
            PromotionRuleEntity r = rules.get(0);
            ruleType  = r.getRuleType();
            maxClaims = r.getMaxClaimsPerUser() != null ? r.getMaxClaimsPerUser() : 1;
            try {
                JsonNode root = objectMapper.readTree(r.getParamsJson());
                minAmount = root.has("minAmount") ? root.get("minAmount").asLong(0) : 0;
                bonusChip = root.has("bonusChip") ? root.get("bonusChip").asLong(0) : 0;
            } catch (Exception ignored) {}
        }
        return PromotionPreviewDto.build(p.getId(), p.getCode(), p.getName(), p.getDescription(),
            p.getThumbnailUrl(), p.getBannerUrl(), p.getStartAt(), p.getEndAt(), p.getIsActive(),
            ruleType, null, maxClaims, minAmount, bonusChip);
    }

    @Transactional
    public void deletePromotion(Long id) {
        PromotionEntity p = getPromotionById(id);
        if ("CASHBACK_WEEKLY".equalsIgnoreCase(p.getCode())) {
            throw new RuntimeException("Cannot delete the system default Cashback program. You can only deactivate it.");
        }
        
        long lockedClaims = claimRepository.countLockedClaimsByPromotionId(id);
        if (lockedClaims > 0)
            throw new RuntimeException("Cannot delete: " + lockedClaims +
                " players are in active wagering (LOCKED). Please deactivate the promotion instead.");

        Number linkedDepositOrders = (Number) entityManager.createNativeQuery(
                "SELECT COUNT(1) FROM payment.deposit_orders WHERE selected_promotion_id = :id")
                .setParameter("id", id)
                .getSingleResult();
        if (linkedDepositOrders != null && linkedDepositOrders.longValue() > 0) {
            long count = linkedDepositOrders.longValue();
            throw new RuntimeException("Cannot delete: " + count +
                (count == 1 ? " deposit order is" : " deposit orders are") +
                " linked to this promotion. Please deactivate the promotion instead.");
        }

        promotionRuleRepository.deleteByPromotionId(id);
        claimRepository.deleteByPromotionId(id);
        deleteImageFile(p.getThumbnailUrl());
        deleteImageFile(p.getBannerUrl());
        promotionRepository.delete(p);
    }

    // ─── 2. Rules ────────────────────────────────────────────────────────────

    public List<PromotionRuleDto> getRulesDtoByPromotion(Long promotionId) {
        return promotionRuleRepository.findByPromotion_IdOrderByIdAsc(promotionId)
                .stream()
                .map(r -> new PromotionRuleDto(r.getId(), r.getRuleType(), r.getParamsJson(), r.getMaxClaimsPerUser()))
                .collect(Collectors.toList());
    }

    @Transactional
    public void saveRule(Long promotionId, String ruleType, String paramsJson, int maxClaimsPerUser) {
        PromotionEntity promo = getPromotionById(promotionId);
        PromotionRuleEntity rule = new PromotionRuleEntity();
        rule.setPromotion(promo);
        rule.setRuleType(ruleType);
        rule.setParamsJson(paramsJson == null || paramsJson.isBlank() ? "{}" : paramsJson.trim());
        rule.setMaxClaimsPerUser(Math.max(0, maxClaimsPerUser));
        promotionRuleRepository.save(rule);
    }

    @Transactional
    public void deleteRule(Long ruleId) {
        if (!promotionRuleRepository.existsById(ruleId))
            throw new RuntimeException("Wagering rule not found: #" + ruleId);
        promotionRuleRepository.deleteById(ruleId);
    }

    // ─── 3. Claims ───────────────────────────────────────────────────────────

    public Page<PromotionClaimEntity> getClaims(String keyword, Long promotionId,
                                                 String wageringStatus, Pageable pageable) {
        return claimRepository.searchClaims(keyword, promotionId, wageringStatus, pageable);
    }

    /**
     * FIX: Thêm notRequired count — trước đây NOT_REQUIRED bị bỏ qua trong stats và filter.
     */
    public Map<String, Long> getClaimStats() {
        Map<String, Long> stats = new LinkedHashMap<>();
        Long chipToday = claimRepository.sumChipGrantedToday();
        stats.put("claimsToday",      claimRepository.countClaimsToday());
        stats.put("chipGrantedToday", chipToday != null ? chipToday : 0L);
        stats.put("pendingWagering",  claimRepository.countPendingWagering());
        stats.put("notRequired",      claimRepository.countNotRequired());
        return stats;
    }
 // ─── Can thiệp thủ công vào Claim ───────────────────────────────────────
    @Transactional
    public void forceCompleteWagering(Long claimId) {
        PromotionClaimEntity claim = claimRepository.findById(claimId)
                .orElseThrow(() -> new RuntimeException("Claim record not found: #" + claimId));
        
        if ("COMPLETED".equals(claim.getWageringStatus())) {
            throw new RuntimeException("This claim wagering requirement is already completed.");
        }
        
        // Ép trạng thái về COMPLETED và cho điểm cược hiện tại = điểm yêu cầu
        claim.setWageringStatus("COMPLETED");
        claim.setCurrentWager(claim.getRequiredWager());
        claimRepository.save(claim);
    }

    @Transactional
    public void cancelClaim(Long claimId) {
        PromotionClaimEntity claim = claimRepository.findById(claimId)
                .orElseThrow(() -> new RuntimeException("Claim record not found: #" + claimId));
        
        if ("COMPLETED".equals(claim.getWageringStatus())) {
            throw new RuntimeException("Cannot cancel a completed claim.");
        }
        
        // Do DB constraint chỉ cho phép LOCKED, COMPLETED, EXPIRED -> Ta dùng EXPIRED để coi như Hủy
        claim.setWageringStatus("EXPIRED"); 
        claimRepository.save(claim);

        // Thu hồi lại số chip đã phát khi Hủy
        if (claim.getGrantedChip() != null && claim.getGrantedChip() > 0) {
            WalletEntity wallet = walletRepository.findByUserId(claim.getUser().getId())
                    .orElseThrow(() -> new RuntimeException("User wallet not found for chip revocation"));

            long amountToDeduct = claim.getGrantedChip();
            if (wallet.getAvailableBalance() >= amountToDeduct) {
                wallet.setAvailableBalance(wallet.getAvailableBalance() - amountToDeduct);
            } else {
                amountToDeduct = wallet.getAvailableBalance(); // Thu hồi tối đa số dư hiện có nếu không đủ
                wallet.setAvailableBalance(0L);
            }
            walletRepository.save(wallet);

            if (amountToDeduct > 0) {
                WalletLedgerEntryEntity ledger = new WalletLedgerEntryEntity();
                ledger.setWallet(wallet);
                ledger.setType("PROMO_REVOKE");
                ledger.setDirection("DEBIT");
                ledger.setAmount(amountToDeduct);
                ledger.setRefType("PROMOTION_CLAIM");
                ledger.setRefId(claim.getId());
                ledger.setIdempotencyKey("REVOKE_CLAIM_" + claim.getId());
                ledger.setCreatedAt(LocalDateTime.now());
                walletLedgerEntryRepository.save(ledger);
            }
        }
    }
    @Transactional(readOnly = true)
    public List<Map<String, Object>> getTopClaimers() {
        String sql = "SELECT TOP 5 u.username, COUNT(c.id) as total_claims, SUM(c.granted_chip) as total_chip " +
                     "FROM promo.promotion_claims c " +
                     "JOIN core.users u ON c.user_id = u.id " +
                     "GROUP BY u.username " +
                     "ORDER BY total_chip DESC";
        
        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery(sql).getResultList();
        List<Map<String, Object>> result = new ArrayList<>();
        
        for (Object[] row : rows) {
            Map<String, Object> map = new HashMap<>();
            map.put("username", row[0]);
            map.put("totalClaims", ((Number) row[1]).longValue());
            map.put("totalChip", ((Number) row[2]).longValue());
            result.add(map);
        }
        return result;
    }

    // ─── 4. VIP Tiers ────────────────────────────────────────────────────────

    public List<VipTierEntity> getAllVipTiers() { return vipTierRepository.findAllByOrderByMinPointsAsc(); }

    @Transactional
    public void updateVipTier(Long id, String name, Long minPoints, String benefitsJson) {
        VipTierEntity tier = vipTierRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("VIP Tier not found: #" + id));
        if (minPoints == null || minPoints < 0) throw new RuntimeException("Minimum points cannot be negative.");
        tier.setName(name.trim());
        tier.setMinPoints(minPoints);
        tier.setBenefitsJson(benefitsJson == null || benefitsJson.isBlank() ? "{}" : benefitsJson.trim());
        vipTierRepository.save(tier);
        entityManager.flush();
        recalculateAllUserVipTiers();
    }

    @Transactional
    public void createVipTier(String code, String name, Long minPoints, String benefitsJson) {
        Number count = (Number) entityManager.createQuery("SELECT COUNT(t) FROM VipTierEntity t WHERE UPPER(t.code) = :code")
                .setParameter("code", code.trim().toUpperCase())
                .getSingleResult();
        if (count.longValue() > 0) {
            throw new RuntimeException("VIP code '" + code.trim().toUpperCase() + "' already exists.");
        }
        VipTierEntity tier = new VipTierEntity();
        tier.setCode(code.trim().toUpperCase());
        tier.setName(name.trim());
        tier.setMinPoints(minPoints != null ? minPoints : 0L);
        tier.setBenefitsJson(benefitsJson == null || benefitsJson.isBlank() ? "{}" : benefitsJson.trim());
        vipTierRepository.save(tier);
        entityManager.flush();
        recalculateAllUserVipTiers();
    }

    @Transactional
    public void deleteVipTier(Long id) {
        VipTierEntity tier = vipTierRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("VIP Tier not found: #" + id));
        Number count = (Number) entityManager.createQuery("SELECT COUNT(v) FROM UserVipEntity v WHERE v.vipTier.id = :id")
                .setParameter("id", id)
                .getSingleResult();
        if (count.longValue() > 0) {
            throw new RuntimeException("Cannot delete: " + count.longValue() + " players are currently in this VIP tier.");
        }
        vipTierRepository.delete(tier);
    }

    private long parseLongFromJson(String json, String key) {
        if (json == null || json.isEmpty()) return 0L;
        try {
            JsonNode node = objectMapper.readTree(json);
            if (node.has(key)) {
                return node.get(key).asLong();
            }
        } catch (Exception e) {
            java.util.regex.Pattern pattern = java.util.regex.Pattern.compile("\"" + java.util.regex.Pattern.quote(key) + "\"\\s*:\\s*([0-9]+)", java.util.regex.Pattern.CASE_INSENSITIVE);
            java.util.regex.Matcher matcher = pattern.matcher(json);
            if (matcher.find()) {
                try {
                    return Long.parseLong(matcher.group(1));
                } catch (Exception ignored) {}
            }
        }
        return 0L;
    }

    private void recalculateAllUserVipTiers() {
        List<VipTierEntity> tiersAsc = vipTierRepository.findAllByOrderByMinPointsAsc();
        if (tiersAsc.isEmpty()) return;

        List<UserVipEntity> userVips = userVipRepository.findAll();
        List<UserVipEntity> toUpdate = new ArrayList<>();

        for (UserVipEntity uv : userVips) {
            long pts = uv.getVipPoints() != null ? uv.getVipPoints() : 0L;
            long userId = uv.getUserId();
            long totalDeposit = vipTierClientRepository.sumSuccessfulDeposits(userId);
            long totalBet = vipTierClientRepository.sumTotalBets(userId);

            VipTierEntity targetTier = tiersAsc.get(0); // Mặc định rớt về tier thấp nhất nếu không đủ điểm

            // Tìm tier cao nhất mà user đủ điều kiện điểm, nạp và cược
            for (int i = tiersAsc.size() - 1; i >= 0; i--) {
                VipTierEntity tier = tiersAsc.get(i);
                long minPts = tier.getMinPoints() != null ? tier.getMinPoints() : 0L;
                long minDeposit = parseLongFromJson(tier.getBenefitsJson(), "minDeposit");
                long minBet = parseLongFromJson(tier.getBenefitsJson(), "minBet");

                // Fallback an toàn như Client-side: nếu DB chưa có thì tính tương đối từ minPoints
                if (minPts > 0) {
                    if (minDeposit <= 0) minDeposit = minPts * 1000L;
                    if (minBet <= 0) minBet = minPts * 200L;
                }

                if (pts >= minPts && totalDeposit >= minDeposit && totalBet >= minBet) {
                    targetTier = tier;
                    break;
                }
            }

            // Nếu tier bị thay đổi, đưa vào danh sách cần update
            if (uv.getVipTier() == null || !uv.getVipTier().getId().equals(targetTier.getId())) {
                uv.setVipTier(targetTier);
                toUpdate.add(uv);
            }
        }

        if (!toUpdate.isEmpty()) {
            userVipRepository.saveAll(toUpdate);
        }
    }

    // ─── 5. User VIP ─────────────────────────────────────────────────────────

    public Page<sopvn.demo.promo.dto.UserVipDto> getUserVipList(String keyword, List<Long> tierIds, Long minPts, Long maxPts, Pageable pageable) {
        StringBuilder countSql = new StringBuilder("SELECT COUNT(v) FROM UserVipEntity v WHERE 1=1");
        StringBuilder querySql = new StringBuilder("SELECT v FROM UserVipEntity v JOIN FETCH v.user JOIN FETCH v.vipTier WHERE 1=1");
        
        Map<String, Object> params = new HashMap<>();
        
        if (keyword != null && !keyword.trim().isEmpty()) {
            String kw = "%" + keyword.trim() + "%";
            String cond = " AND (v.user.username LIKE :kw OR v.user.email LIKE :kw)";
            countSql.append(cond);
            querySql.append(cond);
            params.put("kw", kw);
        }
        if (tierIds != null && !tierIds.isEmpty()) {
            String cond = " AND v.vipTier.id IN (:tierIds)";
            countSql.append(cond);
            querySql.append(cond);
            params.put("tierIds", tierIds);
        }
        if (minPts != null) {
            String cond = " AND v.vipPoints >= :minPts";
            countSql.append(cond);
            querySql.append(cond);
            params.put("minPts", minPts);
        }
        if (maxPts != null) {
            String cond = " AND v.vipPoints <= :maxPts";
            countSql.append(cond);
            querySql.append(cond);
            params.put("maxPts", maxPts);
        }
        
        querySql.append(" ORDER BY v.vipPoints DESC");
        
        var countQuery = entityManager.createQuery(countSql.toString());
        var dataQuery = entityManager.createQuery(querySql.toString(), UserVipEntity.class);
        
        for (Map.Entry<String, Object> entry : params.entrySet()) {
            countQuery.setParameter(entry.getKey(), entry.getValue());
            dataQuery.setParameter(entry.getKey(), entry.getValue());
        }
        
        long total = ((Number) countQuery.getSingleResult()).longValue();
        
        dataQuery.setFirstResult((int) pageable.getOffset());
        dataQuery.setMaxResults(pageable.getPageSize());
        
        List<UserVipEntity> content = dataQuery.getResultList();
        List<sopvn.demo.promo.dto.UserVipDto> dtos = new ArrayList<>();
        for (UserVipEntity uv : content) {
            long userId = uv.getUserId();
            long dep = vipTierClientRepository.sumSuccessfulDeposits(userId);
            long bet = vipTierClientRepository.sumTotalBets(userId);
            
            sopvn.demo.promo.dto.UserVipDto dto = new sopvn.demo.promo.dto.UserVipDto(
                uv.getUserId(),
                uv.getUser().getUsername(),
                uv.getUser().getEmail(),
                uv.getVipPoints(),
                uv.getVipTier().getName(),
                uv.getVipTier().getCode(),
                uv.getUpdatedAt(),
                dep,
                bet
            );
            dtos.add(dto);
        }
        
        return new org.springframework.data.domain.PageImpl<>(dtos, pageable, total);
    }

    public Map<String, Object> getUserVipStats() {
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("totalVipUsers", userVipRepository.count());
        try {
            @SuppressWarnings("unchecked")
            List<Object[]> rows = entityManager.createNativeQuery(
                "SELECT t.id, t.name, COUNT(u.user_id) FROM promo.vip_tiers t LEFT JOIN promo.user_vip u ON t.id = u.vip_tier_id GROUP BY t.id, t.name, t.min_points ORDER BY t.min_points ASC"
            ).getResultList();
            List<Map<String, Object>> tierStats = new ArrayList<>();
            for (Object[] row : rows) {
                Map<String, Object> m = new HashMap<>();
                m.put("tierId", row[0] != null ? ((Number) row[0]).longValue() : null);
                m.put("tierName", row[1]);
                m.put("count", row[2] != null ? ((Number) row[2]).longValue() : 0L);
                tierStats.add(m);
            }
            stats.put("tierStats", tierStats);
        } catch (Exception e) {
            stats.put("tierStats", new ArrayList<>());
        }
        return stats;
    }

    // ─── 6. Missions ─────────────────────────────────────────────────────────

    public Page<MissionEntity> getMissions(String keyword, String period, Boolean isActive, Pageable pageable) {
        return missionRepository.searchMissions(keyword, period, isActive, pageable);
    }

    public Map<String, Long> getMissionStats() {
        return Map.of(
            "totalActive",   missionRepository.countByIsActive(true),
            "totalInactive", missionRepository.countByIsActive(false)
        );
    }

    @Transactional
    public void createMission(String code, String name, String period, String targetJson,
                               Long rewardChip, MultipartFile thumbnailFile, MultipartFile bannerFile)
            throws IOException {
        if (missionRepository.existsByCodeIgnoreCase(code.trim()))
            throw new RuntimeException("Mission code '" + code + "' already exists.");
        if (rewardChip == null || rewardChip <= 0)
            throw new RuntimeException("Chip reward must be greater than 0.");
        MissionEntity m = new MissionEntity();
        m.setCode(code.trim().toUpperCase()); m.setName(name.trim()); m.setPeriod(period);
        m.setTargetJson(targetJson == null || targetJson.isBlank() ? "{}" : targetJson.trim());
        m.setRewardChip(rewardChip);
        m.setThumbnailUrl(saveImage(thumbnailFile, MISSION_IMAGE_UPLOAD_DIR, MISSION_IMAGE_URL_PREFIX));
        m.setBannerUrl(saveImage(bannerFile, MISSION_IMAGE_UPLOAD_DIR, MISSION_IMAGE_URL_PREFIX));
        m.setIsActive(true);
        missionRepository.save(m);
    }

    @Transactional
    public void updateMission(Long id, String name, String period, String targetJson,
                               Long rewardChip, MultipartFile thumbnailFile, MultipartFile bannerFile)
            throws IOException {
        MissionEntity m = missionRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Mission not found: #" + id));
        m.setName(name.trim()); m.setPeriod(period);
        m.setTargetJson(targetJson == null || targetJson.isBlank() ? "{}" : targetJson.trim());
        if (rewardChip != null && rewardChip > 0) m.setRewardChip(rewardChip);

        String newThumb = saveImage(thumbnailFile, MISSION_IMAGE_UPLOAD_DIR, MISSION_IMAGE_URL_PREFIX);
        if (newThumb != null) { deleteImageFile(m.getThumbnailUrl()); m.setThumbnailUrl(newThumb); }
        String newBanner = saveImage(bannerFile, MISSION_IMAGE_UPLOAD_DIR, MISSION_IMAGE_URL_PREFIX);
        if (newBanner != null) { deleteImageFile(m.getBannerUrl()); m.setBannerUrl(newBanner); }
        missionRepository.save(m);
    }

    @Transactional
    public void toggleMission(Long id) {
        MissionEntity m = missionRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Mission not found: #" + id));
        m.setIsActive(!Boolean.TRUE.equals(m.getIsActive()));
        missionRepository.save(m);
    }

    @Transactional
    public void deleteMission(Long id) {
        MissionEntity m = missionRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Mission not found: #" + id));
        Number inProgress = (Number) entityManager.createNativeQuery(
                "SELECT COUNT(1) FROM promo.mission_progress WHERE mission_id = ? AND status = N'IN_PROGRESS'")
                .setParameter(1, id).getSingleResult();
        if (inProgress != null && inProgress.longValue() > 0)
            throw new RuntimeException("Cannot delete: " + inProgress.longValue() +
                " players are active (IN_PROGRESS). Please deactivate the mission instead.");
        entityManager.createNativeQuery("DELETE FROM promo.mission_progress WHERE mission_id = ?")
                .setParameter(1, id).executeUpdate();
        deleteImageFile(m.getThumbnailUrl());
        deleteImageFile(m.getBannerUrl());
        missionRepository.delete(m);
    }

    @Transactional(readOnly = true)
    @SuppressWarnings("unchecked")
    public List<MissionProgressDto> getMissionProgress(Long missionId, String statusFilter, String keyword) {
        boolean filtered = statusFilter != null && !statusFilter.isBlank();
        boolean searched = keyword != null && !keyword.isBlank();
 
        // Build SQL động — tránh truyền NULL vào SQL Server native query
        String sql =
            "SELECT mp.id, u.id, u.username, u.email, " +
            "       mp.progress_json, mp.status, mp.updated_at " +
            "FROM promo.mission_progress mp " +
            "JOIN core.users u ON u.id = mp.user_id " +
            "WHERE mp.mission_id = :missionId " +
            (filtered ? "AND mp.status = :status " : "") +
            (searched ? "AND (u.username LIKE :keyword OR u.email LIKE :keyword) " : "") +
            "ORDER BY mp.updated_at DESC";
 
        var q = entityManager.createNativeQuery(sql)
                .setParameter("missionId", missionId);
        if (filtered) q.setParameter("status", statusFilter);
        if (searched) q.setParameter("keyword", "%" + keyword.trim() + "%");
 
        List<Object[]> rows = q.getResultList();
 
        return rows.stream().map(row -> {
            Long progressId     = ((Number) row[0]).longValue();
            Long userId         = ((Number) row[1]).longValue();
            String username     = (String) row[2];
            String email        = (String) row[3];
            String progressJson = (String) row[4];
            String status       = (String) row[5];
 
            // SQL Server datetime2 có thể trả về Timestamp hoặc DateTimeOffset
            LocalDateTime updatedAt = null;
            if (row[6] != null) {
                try {
                    if (row[6] instanceof java.sql.Timestamp ts) {
                        updatedAt = ts.toLocalDateTime();
                    } else if (row[6] instanceof java.util.Date d) {
                        updatedAt = d.toInstant()
                                     .atZone(java.time.ZoneId.systemDefault())
                                     .toLocalDateTime();
                    } else {
                        // fallback: cắt chuỗi toString (vd: "2026-03-30 10:15:00.0")
                        String s = row[6].toString().replace(" ", "T");
                        if (s.length() > 19) s = s.substring(0, 19);
                        updatedAt = LocalDateTime.parse(s);
                    }
                } catch (Exception ignored) {}
            }
 
            MissionProgressDto dto = new MissionProgressDto(
                    progressId, userId, username, email, progressJson, status, updatedAt);
            dto.setProgressDisplay(buildProgressDisplay(progressJson));
            return dto;
        }).collect(Collectors.toList());
    }

    /**
     * Đếm theo từng status cho 1 mission — dùng để hiện badge count trên nút.
     */
    @Transactional(readOnly = true)
    public Map<String, Long> getMissionProgressStats(Long missionId) {
        Object[] row = (Object[]) entityManager.createNativeQuery(
            "SELECT " +
            "    COUNT(1) AS total, " +
            "    SUM(CASE WHEN status = N'IN_PROGRESS' THEN 1 ELSE 0 END) AS in_progress, " +
            "    SUM(CASE WHEN status = N'COMPLETED'   THEN 1 ELSE 0 END) AS completed, " +
            "    SUM(CASE WHEN status = N'CLAIMED'     THEN 1 ELSE 0 END) AS claimed " +
            "FROM promo.mission_progress " +
            "WHERE mission_id = :missionId")
                .setParameter("missionId", missionId)
                .getSingleResult();
 
        Map<String, Long> m = new LinkedHashMap<>();
        m.put("total",      toLong(row[0]));
        m.put("inProgress", toLong(row[1]));
        m.put("completed",  toLong(row[2]));
        m.put("claimed",    toLong(row[3]));
        return m;
    }

    /**
     * Tổng hợp stats cho tất cả missions — dùng trên stats cards.
     */
    public Map<String, Long> getGlobalMissionProgressStats() {
        Map<String, Long> stats = new LinkedHashMap<>();
        try {
            Object[] row = (Object[]) entityManager.createNativeQuery("""
                SELECT
                    SUM(CASE WHEN status = N'IN_PROGRESS' THEN 1 ELSE 0 END),
                    SUM(CASE WHEN status = N'COMPLETED'   THEN 1 ELSE 0 END),
                    SUM(CASE WHEN status = N'CLAIMED'     THEN 1 ELSE 0 END)
                FROM promo.mission_progress
                """).getSingleResult();
            stats.put("totalInProgress", row[0] != null ? ((Number) row[0]).longValue() : 0L);
            stats.put("totalCompleted",  row[1] != null ? ((Number) row[1]).longValue() : 0L);
            stats.put("totalClaimed",    row[2] != null ? ((Number) row[2]).longValue() : 0L);
        } catch (Exception ignored) {
            stats.put("totalInProgress", 0L);
            stats.put("totalCompleted",  0L);
            stats.put("totalClaimed",    0L);
        }
        return stats;
    }

    // ─── 7. PROMO CODE claim (admin verify) ──────────────────────────────────

    /**
     * Kiểm tra một promo code có hợp lệ không — trả về thông tin claim nếu có.
     * Admin dùng để xem trạng thái của 1 code trước khi xử lý thủ công nếu cần.
     *
     * Rule type PROMO_CODE: params_json = {"promoCode": "SUMMER50", "bonusChip": 200}
     * Logic: 1 code = 1 rule trong 1 promotion; maxClaimsPerUser kiểm soát số lần claim.
     */
    @Transactional(readOnly = true)
    public Map<String, Object> lookupPromoCode(String code) {
        Map<String, Object> result = new LinkedHashMap<>();
        if (code == null || code.isBlank()) {
            result.put("found", false);
            result.put("message", "Code cannot be empty.");
            return result;
        }

        // Tìm rule có type=PROMO_CODE và params_json chứa promoCode khớp
        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery("""
            SELECT pr.id, pr.promotion_id, pr.params_json, pr.max_claims_per_user,
                   p.code, p.name, p.is_active, p.end_at,
                   (SELECT COUNT(1) FROM promo.promotion_claims pc
                    WHERE pc.promotion_id = pr.promotion_id) AS total_claims
            FROM promo.promotion_rules pr
            JOIN promo.promotions p ON p.id = pr.promotion_id
            WHERE pr.rule_type = N'PROMO_CODE'
              AND JSON_VALUE(pr.params_json, '$.promoCode') = :code
            """)
                .setParameter("code", code.trim().toUpperCase())
                .getResultList();

        if (rows.isEmpty()) {
            result.put("found", false);
            result.put("message", "Promotion code '" + code + "' not found.");
            return result;
        }

        Object[] row = rows.get(0);
        result.put("found", true);
        result.put("ruleId",          ((Number) row[0]).longValue());
        result.put("promotionId",     ((Number) row[1]).longValue());
        result.put("paramsJson",      row[2]);
        result.put("maxClaimsPerUser",((Number) row[3]).intValue());
        result.put("promoCode",       row[4]);
        result.put("promoName",       row[5]);
        result.put("isActive",        row[6]);
        result.put("endAt",           row[7]);
        result.put("totalClaims",     ((Number) row[8]).longValue());
        return result;
    }

    @Transactional
    public void forceCompleteMissionProgress(Long progressId) {
        String progressJson = "{}";
        try {
            progressJson = (String) entityManager.createNativeQuery(
                "SELECT progress_json FROM promo.mission_progress WHERE id = :id")
                .setParameter("id", progressId)
                .getSingleResult();
        } catch (Exception ignored) {}
        
        try {
            Map<String, Object> map = objectMapper.readValue(progressJson, Map.class);
            if (map.containsKey("current") && map.containsKey("target")) {
                map.put("current", map.get("target"));
            }
            if (map.containsKey("betAmount") && map.containsKey("targetAmount")) {
                map.put("betAmount", map.get("targetAmount"));
            }
            if (map.containsKey("depositTarget")) {
                map.put("depositAmount", map.get("depositTarget"));
            }
            if (map.containsKey("wagerTarget")) {
                map.put("wagerAmount", map.get("wagerTarget"));
            }
            map.put("progressPercent", 100);
            progressJson = objectMapper.writeValueAsString(map);
        } catch (Exception ignored) {}

        entityManager.createNativeQuery(
            "UPDATE promo.mission_progress " +
            "SET status = N'COMPLETED', progress_json = :progressJson, " +
            "completed_at = COALESCE(completed_at, :now), updated_at = :now " +
            "WHERE id = :id")
            .setParameter("progressJson", progressJson)
            .setParameter("now", LocalDateTime.now())
            .setParameter("id", progressId)
            .executeUpdate();
    }

    // ─── Private helpers ──────────────────────────────────────────────────────

    private long toLong(Object val) {
        return val != null ? ((Number) val).longValue() : 0L;
    }
    
    /**
     * Parse progress_json và tạo chuỗi hiển thị thân thiện.
     * vd: {"current":7,"target":10} → "7 / 10"
     *     {"betAmount":50000,"targetAmount":100000} → "50.000 / 100.000 chip"
     */
    private String buildProgressDisplay(String progressJson) {
        if (progressJson == null || progressJson.isBlank() || progressJson.equals("{}")) return "—";
        try {
            JsonNode root = objectMapper.readTree(progressJson);
            // Nhiệm vụ nạp + cược thực tế
            if (root.has("depositTarget") || root.has("wagerTarget")) {
                long deposit = root.has("depositAmount") ? root.get("depositAmount").asLong(0) : 0;
                long depositTarget = root.has("depositTarget") ? root.get("depositTarget").asLong(0) : 0;
                long wager = root.has("wagerAmount") ? root.get("wagerAmount").asLong(0) : 0;
                long wagerTarget = root.has("wagerTarget") ? root.get("wagerTarget").asLong(0) : 0;
                return "Nạp " + formatNumber(deposit) + "/" + formatNumber(depositTarget)
                        + " • Cược " + formatNumber(wager) + "/" + formatNumber(wagerTarget);
            }
            // Pattern phổ biến: current + target
            if (root.has("current") && root.has("target")) {
                long cur = root.get("current").asLong(0);
                long tgt = root.get("target").asLong(0);
                return formatNumber(cur) + " / " + formatNumber(tgt);
            }
            // Pattern bet amount
            if (root.has("betAmount") && root.has("targetAmount")) {
                long cur = root.get("betAmount").asLong(0);
                long tgt = root.get("targetAmount").asLong(0);
                return formatNumber(cur) + " / " + formatNumber(tgt) + " chip";
            }
            // Fallback: show raw (cắt ngắn)
            String raw = progressJson;
            return raw.length() > 60 ? raw.substring(0, 60) + "…" : raw;
        } catch (Exception e) {
            return progressJson.length() > 50 ? progressJson.substring(0, 50) + "…" : progressJson;
        }
    }


    private String formatNumber(long value) {
        return String.format("%,d", Math.max(0, value)).replace(',', '.');
    }

    private String saveImage(MultipartFile file, String uploadDir, String urlPrefix) throws IOException {
        if (file == null || file.isEmpty()) return null;
        String originalName = file.getOriginalFilename();
        if (originalName == null || originalName.isBlank()) return null;
        String ext = originalName.contains(".")
                ? originalName.substring(originalName.lastIndexOf(".")).toLowerCase() : ".jpg";
        if (!ALLOWED_EXTS.contains(ext))
            throw new RuntimeException("Only images are accepted (" + String.join(" ", ALLOWED_EXTS) + ").");
        String filename = UUID.randomUUID().toString().replace("-", "") + ext;
        Path dir = Paths.get(System.getProperty("user.dir"), uploadDir);
        Files.createDirectories(dir);
        file.transferTo(dir.resolve(filename).toFile());
        return urlPrefix + filename;
    }

    private void deleteImageFile(String imageUrl) {
        if (imageUrl == null || imageUrl.isBlank() || !imageUrl.startsWith("/uploads/")) return;
        try { Files.deleteIfExists(Paths.get(System.getProperty("user.dir")).resolve(imageUrl.substring(1))); }
        catch (IOException ignored) {}
    }

    private boolean computeIsActive(LocalDateTime endAt) { return !endAt.isBefore(LocalDateTime.now()); }

    private void validateDates(LocalDateTime startAt, LocalDateTime endAt) {
        if (endAt.isBefore(startAt) || endAt.isEqual(startAt))
            throw new RuntimeException("End date must be after start date.");
    }
}