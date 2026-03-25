package sopvn.demo.promo.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import sopvn.demo.promo.dto.PromotionPreviewDto;
import sopvn.demo.promo.dto.PromotionRuleDto;
import sopvn.demo.promo.entity.*;
import sopvn.demo.promo.repository.*;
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

    // Ảnh lưu vào uploads/ nằm NGOÀI classpath → không bị đóng gói vào JAR.
    // Spring serve qua ResourceHandler /uploads/** → uploads/ (khai báo trong WebMvcConfig).
    // Thư mục tính từ working dir (project root khi chạy IDE / mvn spring-boot:run).
    private static final String IMAGE_UPLOAD_DIR = "uploads/admin/images/promo";
    private static final String IMAGE_URL_PREFIX  = "/uploads/admin/images/promo/";

    @Autowired private PromotionRepository promotionRepository;
    @Autowired private PromotionRuleRepository promotionRuleRepository;
    @Autowired private PromotionClaimRepository claimRepository;
    @Autowired private MissionRepository missionRepository;
    @Autowired private PromoVipTierRepository vipTierRepository;
    @Autowired private UserVipRepository userVipRepository;

    // ─── 1. Promotions ───────────────────────────────────────────────────────

    public Page<PromotionEntity> getPromotions(String keyword, Boolean isActive, Pageable pageable) {
        return promotionRepository.searchPromotions(keyword, isActive, pageable);
    }

    public PromotionEntity getPromotionById(Long id) {
        return promotionRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy khuyến mãi #" + id));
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
            throw new RuntimeException("Mã khuyến mãi '" + code.toUpperCase() + "' đã tồn tại.");
        if (promotionRepository.existsByNameIgnoreCase(name.trim()))
            throw new RuntimeException("Tên khuyến mãi '" + name + "' đã được dùng. Vui lòng chọn tên khác.");
        validateDates(startAt, endAt);

        PromotionEntity p = new PromotionEntity();
        p.setCode(code.trim().toUpperCase());
        p.setName(name.trim());
        p.setDescription(description);
        p.setThumbnailUrl(saveImage(thumbnailFile));
        p.setBannerUrl(saveImage(bannerFile));
        p.setStartAt(startAt);
        p.setEndAt(endAt);
        p.setIsActive(computeIsActive(endAt));
        promotionRepository.save(p);
    }

    @Transactional
    public void updatePromotion(Long id, String name, String description,
                                MultipartFile thumbnailFile, MultipartFile bannerFile,
                                LocalDateTime startAt, LocalDateTime endAt) throws IOException {
        PromotionEntity p = getPromotionById(id);
        if (promotionRepository.existsByNameIgnoreCaseAndIdNot(name.trim(), id))
            throw new RuntimeException("Tên '" + name + "' đã được dùng bởi chương trình khác.");
        validateDates(startAt, endAt);

        p.setName(name.trim());
        p.setDescription(description);
        p.setStartAt(startAt);
        p.setEndAt(endAt);
        // FIX: Status liên kết chặt với endAt
        //   endAt đã qua  → LUÔN tắt (KM hết hạn không thể active)
        //   endAt chưa qua → LUÔN bật lại (admin vừa cập nhật ngày mới hợp lệ)
        p.setIsActive(!endAt.isBefore(LocalDateTime.now()));

        String newThumb = saveImage(thumbnailFile);
        String newBanner = saveImage(bannerFile);
        if (newThumb != null)  p.setThumbnailUrl(newThumb);
        if (newBanner != null) p.setBannerUrl(newBanner);

        promotionRepository.save(p);
    }

    @Transactional
    public void togglePromotion(Long id) {
        PromotionEntity p = getPromotionById(id);
        if (!Boolean.TRUE.equals(p.getIsActive()) && p.getEndAt().isBefore(LocalDateTime.now()))
            throw new RuntimeException("Không thể bật lại KM đã hết hạn. Hãy cập nhật ngày kết thúc trước.");
        p.setIsActive(!Boolean.TRUE.equals(p.getIsActive()));
        promotionRepository.save(p);
    }

    /**
     * Lấy dữ liệu preview — hiển thị promo đúng như client sẽ thấy.
     * Không filter isActive, dùng cho admin preview kể cả promo đang TẮT/hết hạn.
     */
    public PromotionPreviewDto getPreviewData(Long id) {
        PromotionEntity p = getPromotionById(id);
        // Lấy rule đầu tiên để tính badge/rewardText/conditionText
        List<PromotionRuleEntity> rules = promotionRuleRepository.findByPromotion_IdOrderByIdAsc(id);
        String ruleType = null; long minAmount = 0; long bonusChip = 0; int maxClaims = 1;
        if (!rules.isEmpty()) {
            PromotionRuleEntity r = rules.get(0);
            ruleType   = r.getRuleType();
            maxClaims  = r.getMaxClaimsPerUser() != null ? r.getMaxClaimsPerUser() : 1;
            try {
                ObjectMapper om = new ObjectMapper();
                JsonNode root = om.readTree(r.getParamsJson());
                minAmount = root.has("minAmount") ? root.get("minAmount").asLong(0) : 0;
                bonusChip = root.has("bonusChip") ? root.get("bonusChip").asLong(0) : 0;
            } catch (Exception ignored) {}
        }
        return PromotionPreviewDto.build(
            p.getId(), p.getCode(), p.getName(), p.getDescription(),
            p.getThumbnailUrl(), p.getBannerUrl(),
            p.getStartAt(), p.getEndAt(), p.getIsActive(),
            ruleType, null, maxClaims, minAmount, bonusChip
        );
    }

        /**
     * Xóa promotion.
     * Cascade: rules tự xóa qua DB FK (promotion_rules có FK → promotions).
     * Claims: kiểm tra không có LOCKED wagering trước khi xóa.
     * Nếu đang có user nhận thưởng chưa hoàn cược → từ chối xóa để bảo toàn dữ liệu.
     */
    @Transactional
    public void deletePromotion(Long id) {
        PromotionEntity p = getPromotionById(id);

        // Không cho xóa nếu đang có claims LOCKED (user đang trong wagering period)
        long lockedClaims = claimRepository.countLockedClaimsByPromotionId(id);
        if (lockedClaims > 0) {
            throw new RuntimeException(
                "Không thể xóa: có " + lockedClaims + " người dùng đang trong giai đoạn hoàn cược (LOCKED). " +
                "Hãy đợi hết hạn wagering hoặc tắt chương trình thay vì xóa.");
        }

        // Xóa rules trước (phòng trường hợp DB không có ON DELETE CASCADE)
        promotionRuleRepository.deleteByPromotionId(id);

        // Xóa claims (không LOCKED — đã check trên)
        claimRepository.deleteByPromotionId(id);

        // Xóa promotion
        promotionRepository.delete(p);
    }

    // ─── 2. Rules ────────────────────────────────────────────────────────────

    public List<PromotionRuleEntity> getRulesByPromotion(Long promotionId) {
        return promotionRuleRepository.findByPromotion_IdOrderByIdAsc(promotionId);
    }

    /** FIX: Trả DTO — tránh Jackson serialize lazy field promotion → lỗi serialization. */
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
    public void updateRule(Long ruleId, String ruleType, String paramsJson, int maxClaimsPerUser) {
        PromotionRuleEntity rule = promotionRuleRepository.findById(ruleId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy rule #" + ruleId));
        rule.setRuleType(ruleType);
        rule.setParamsJson(paramsJson == null || paramsJson.isBlank() ? "{}" : paramsJson.trim());
        rule.setMaxClaimsPerUser(Math.max(0, maxClaimsPerUser));
        promotionRuleRepository.save(rule);
    }

    @Transactional
    public void deleteRule(Long ruleId) {
        if (!promotionRuleRepository.existsById(ruleId))
            throw new RuntimeException("Không tìm thấy rule #" + ruleId);
        promotionRuleRepository.deleteById(ruleId);
    }

    // ─── 3. Claims ───────────────────────────────────────────────────────────

    public Page<PromotionClaimEntity> getClaims(String keyword, Long promotionId,
                                                 String wageringStatus, Pageable pageable) {
        return claimRepository.searchClaims(keyword, promotionId, wageringStatus, pageable);
    }

    public Map<String, Long> getClaimStats() {
        Map<String, Long> stats = new LinkedHashMap<>();
        Long chipToday = claimRepository.sumChipGrantedToday();
        stats.put("claimsToday",     claimRepository.countClaimsToday());
        stats.put("chipGrantedToday", chipToday != null ? chipToday : 0L);
        stats.put("pendingWagering", claimRepository.countPendingWagering());
        return stats;
    }

    // ─── 4. VIP Tiers ────────────────────────────────────────────────────────

    public List<VipTierEntity> getAllVipTiers() { return vipTierRepository.findAllByOrderByMinPointsAsc(); }

    public VipTierEntity getVipTierById(Long id) {
        return vipTierRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy VIP tier #" + id));
    }

    @Transactional
    public void updateVipTier(Long id, String name, Long minPoints, String benefitsJson) {
        VipTierEntity tier = getVipTierById(id);
        if (minPoints == null || minPoints < 0) throw new RuntimeException("Điểm tối thiểu không được âm.");
        tier.setName(name.trim());
        tier.setMinPoints(minPoints);
        tier.setBenefitsJson(benefitsJson == null || benefitsJson.isBlank() ? "{}" : benefitsJson.trim());
        vipTierRepository.save(tier);
    }

    // ─── 5. User VIP ─────────────────────────────────────────────────────────

    public Page<UserVipEntity> getUserVipList(String keyword, Long tierId, Pageable pageable) {
        return userVipRepository.searchUserVip(keyword, tierId, pageable);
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
                               Long rewardChip, String thumbnailUrl, String bannerUrl) {
        if (missionRepository.existsByCodeIgnoreCase(code.trim()))
            throw new RuntimeException("Mã nhiệm vụ '" + code + "' đã tồn tại.");
        if (rewardChip == null || rewardChip <= 0)
            throw new RuntimeException("Phần thưởng chip phải lớn hơn 0.");
        MissionEntity m = new MissionEntity();
        m.setCode(code.trim().toUpperCase()); m.setName(name.trim()); m.setPeriod(period);
        m.setTargetJson(targetJson == null || targetJson.isBlank() ? "{}" : targetJson.trim());
        m.setRewardChip(rewardChip); m.setThumbnailUrl(thumbnailUrl); m.setBannerUrl(bannerUrl);
        m.setIsActive(true);
        missionRepository.save(m);
    }

    @Transactional
    public void updateMission(Long id, String name, String period, String targetJson,
                               Long rewardChip, String thumbnailUrl, String bannerUrl) {
        MissionEntity m = missionRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy mission #" + id));
        m.setName(name.trim()); m.setPeriod(period);
        m.setTargetJson(targetJson == null || targetJson.isBlank() ? "{}" : targetJson.trim());
        if (rewardChip != null && rewardChip > 0) m.setRewardChip(rewardChip);
        m.setThumbnailUrl(thumbnailUrl); m.setBannerUrl(bannerUrl);
        missionRepository.save(m);
    }

    @Transactional
    public void toggleMission(Long id) {
        MissionEntity m = missionRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy mission #" + id));
        m.setIsActive(!Boolean.TRUE.equals(m.getIsActive()));
        missionRepository.save(m);
    }

    // ─── Private helpers ─────────────────────────────────────────────────────

    /**
     * Lưu ảnh vào uploads/admin/images/promo/ (ngoài classpath).
     *
     * Spring Boot không tự serve thư mục ngoài classpath → cần ResourceHandler
     * trong WebMvcConfig: /uploads/** → {project.root}/uploads/
     *
     * 1 CHIP = 1.000 VND. Giá trị minAmount trong params là VND.
     * Khi hiển thị: minAmount / 1000 = số CHIP tương đương.
     */
    private String saveImage(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) return null;
        String originalName = file.getOriginalFilename();
        if (originalName == null || originalName.isBlank()) return null;

        String ext = originalName.contains(".")
                ? originalName.substring(originalName.lastIndexOf(".")).toLowerCase() : ".jpg";
        if (!List.of(".jpg", ".jpeg", ".png", ".webp", ".gif").contains(ext))
            throw new RuntimeException("Chỉ chấp nhận ảnh (.jpg .jpeg .png .webp .gif).");

        String filename = UUID.randomUUID().toString().replace("-", "") + ext;

        // Đường dẫn tuyệt đối: {project.root}/uploads/admin/images/promo/
        Path dir = Paths.get(System.getProperty("user.dir"), IMAGE_UPLOAD_DIR);
        Files.createDirectories(dir);
        file.transferTo(dir.resolve(filename).toFile());

        return IMAGE_URL_PREFIX + filename;
    }

    private boolean computeIsActive(LocalDateTime endAt) {
        return !endAt.isBefore(LocalDateTime.now());
    }

    private void validateDates(LocalDateTime startAt, LocalDateTime endAt) {
        if (endAt.isBefore(startAt) || endAt.isEqual(startAt))
            throw new RuntimeException("Ngày kết thúc phải sau ngày bắt đầu.");
    }
}