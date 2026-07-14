package sopvn.demo.client.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Service;
import sopvn.demo.client.viewmodel.TransactionHistoryVm;
import sopvn.demo.payment.entity.DepositOrderEntity;
import sopvn.demo.payment.entity.DepositPackageEntity;
import sopvn.demo.payment.entity.WithdrawRequestEntity;
import sopvn.demo.payment.repository.DepositOrderRepository;
import sopvn.demo.payment.repository.WithdrawRequestRepository;
import sopvn.demo.payment.service.DepositOrderLifecycleService;
import sopvn.demo.promo.entity.PromotionClaimEntity;
import sopvn.demo.promo.repository.PromotionClaimRepository;
import sopvn.demo.payment.service.WagerRequirementService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class TransactionHistoryService {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final DepositOrderRepository depositOrderRepository;
    private final WithdrawRequestRepository withdrawRequestRepository;
    private final PromotionClaimRepository promotionClaimRepository;
    private final DepositOrderLifecycleService depositOrderLifecycleService;
    private final WagerRequirementService wagerRequirementService;

    @PersistenceContext(unitName = "core")
    private EntityManager coreEm;

    public TransactionHistoryService(DepositOrderRepository depositOrderRepository,
                                     WithdrawRequestRepository withdrawRequestRepository,
                                     PromotionClaimRepository promotionClaimRepository,
                                     DepositOrderLifecycleService depositOrderLifecycleService,
                                     WagerRequirementService wagerRequirementService) {
        this.depositOrderRepository = depositOrderRepository;
        this.withdrawRequestRepository = withdrawRequestRepository;
        this.promotionClaimRepository = promotionClaimRepository;
        this.depositOrderLifecycleService = depositOrderLifecycleService;
        this.wagerRequirementService = wagerRequirementService;
    }

    public TransactionHistoryVm build(Long uid,
                                      String tab,
                                      String range,
                                      String from,
                                      String to,
                                      String status,
                                      String q,
                                      Integer requestedPage,
                                      Integer requestedSize) {
        depositOrderLifecycleService.expireStalePendingOrdersForUser(uid);
        wagerRequirementService.refreshAndSummarize(uid == null ? 0L : uid);

        TransactionHistoryVm vm = new TransactionHistoryVm();
        vm.setTab(normalizeTab(tab));
        vm.setRange(normalizeRange(range));
        vm.setFrom(from);
        vm.setTo(to);
        vm.setStatus(status == null ? "ALL" : status.trim().toUpperCase(Locale.ROOT));
        vm.setQ(q == null ? "" : q.trim());
        vm.setStatusOptions(buildStatusOptions(vm.getTab()));

        LocalDateTime fromAt = resolveFrom(vm.getRange(), from);
        LocalDateTime toAt = resolveTo(vm.getRange(), from, to);
        String keyword = vm.getQ().toLowerCase(Locale.ROOT);
        String statusFilter = vm.getStatus();
        List<TransactionHistoryVm.Row> rows = new ArrayList<>();

        if ("all".equals(vm.getTab()) || "deposit".equals(vm.getTab())) {
            Map<Long, PromotionClaimEntity> claimByOrderId = loadDepositClaims(uid);
            for (DepositOrderEntity deposit : depositOrderRepository.findHistoryByUserId(uid)) {
                if (!within(deposit.getCreatedAt(), fromAt, toAt)
                        || !matchDepositStatus(deposit.getStatus(), statusFilter, vm.getTab())
                        || !matchDepositKeyword(deposit, keyword)) {
                    continue;
                }
                rows.add(toDepositRow(deposit, claimByOrderId.get(deposit.getId())));
            }
        }

        List<WithdrawRequestEntity> withdraws = List.of();
        if ("all".equals(vm.getTab()) || "withdraw".equals(vm.getTab()) || "refund".equals(vm.getTab())) {
            withdraws = withdrawRequestRepository.findAllByUser_IdOrderByCreatedAtDesc(uid);
        }

        if ("all".equals(vm.getTab()) || "withdraw".equals(vm.getTab())) {
            for (WithdrawRequestEntity withdraw : withdraws) {
                if (!within(withdraw.getCreatedAt(), fromAt, toAt)
                        || !matchWithdrawStatus(withdraw.getStatus(), statusFilter, false, vm.getTab())
                        || !matchWithdrawKeyword(withdraw, keyword)) {
                    continue;
                }
                rows.add(toWithdrawRow(withdraw));
            }
        }

        if ("refund".equals(vm.getTab())) {
            for (WithdrawRequestEntity withdraw : withdraws) {
                if (!within(withdraw.getCreatedAt(), fromAt, toAt)
                        || !isRefundStatus(withdraw.getStatus())
                        || !matchWithdrawStatus(withdraw.getStatus(), statusFilter, true, vm.getTab())
                        || !matchWithdrawKeyword(withdraw, keyword)) {
                    continue;
                }
                rows.add(toRefundRow(withdraw));
            }
        }

        if ("all".equals(vm.getTab()) || "refund".equals(vm.getTab())) {
            for (PromotionClaimEntity claim : promotionClaimRepository.findProgressByUserId(uid)) {
                if (!WagerRequirementService.REF_CASHBACK_GAME.equalsIgnoreCase(claim.getRefType())
                        || !within(claim.getClaimAt(), fromAt, toAt)
                        || !matchCashbackStatus(claim, statusFilter)
                        || !matchCashbackKeyword(claim, keyword)) {
                    continue;
                }
                rows.add(toCashbackRow(claim));
            }
        }

        rows = rows.stream()
                .sorted(Comparator.comparing(TransactionHistoryVm.Row::getCreatedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .collect(Collectors.toList());

        // Tổng hợp được tính trên toàn bộ kết quả sau khi lọc, không chỉ riêng trang hiện tại.
        vm.setSummary(buildSummary(rows));

        int size = normalizeSize(requestedSize);
        int page = normalizePage(requestedPage);
        long totalRows = rows.size();
        int totalPages = totalRows == 0 ? 1 : (int) Math.ceil(totalRows / (double) size);
        page = Math.min(page, totalPages);

        int fromIndex = (page - 1) * size;
        int toIndex = Math.min(fromIndex + size, rows.size());
        List<TransactionHistoryVm.Row> pageRows = fromIndex >= rows.size()
                ? List.of()
                : new ArrayList<>(rows.subList(fromIndex, toIndex));

        vm.setRows(pageRows);
        vm.setPage(page);
        vm.setSize(size);
        vm.setTotalRows(totalRows);
        vm.setTotalPages(totalPages);
        vm.setHasPrev(page > 1);
        vm.setHasNext(page < totalPages);
        vm.setPageStart(Math.max(1, page - 2));
        vm.setPageEnd(Math.min(totalPages, page + 2));
        vm.setFromRow(totalRows == 0 ? 0 : fromIndex + 1L);
        vm.setToRow(toIndex);
        return vm;
    }


    private int normalizePage(Integer page) {
        return page == null ? 1 : Math.max(page, 1);
    }

    private int normalizeSize(Integer size) {
        if (size == null || size <= 0) {
            return 20;
        }
        return Math.min(size, 100);
    }

    private Map<Long, PromotionClaimEntity> loadDepositClaims(Long userId) {
        Map<Long, PromotionClaimEntity> result = new HashMap<>();
        for (PromotionClaimEntity claim : promotionClaimRepository.findProgressByUserId(userId)) {
            if (!"DEPOSIT_ORDER".equalsIgnoreCase(claim.getRefType()) || claim.getRefId() == null) {
                continue;
            }
            // Danh sách đã sắp mới nhất trước, giữ claim đầu tiên của mỗi đơn.
            result.putIfAbsent(claim.getRefId(), claim);
        }
        return result;
    }

    private TransactionHistoryVm.Summary buildSummary(List<TransactionHistoryVm.Row> rows) {
        TransactionHistoryVm.Summary summary = new TransactionHistoryVm.Summary();
        summary.setCount(rows.size());
        BigDecimal successfulDepositVnd = BigDecimal.ZERO;
        long withdrawChip = 0L;
        long refundChip = 0L;
        long depositSuccess = 0L;
        long depositPending = 0L;
        long depositFailed = 0L;
        long depositExpired = 0L;

        for (TransactionHistoryVm.Row row : rows) {
            if ("deposit".equals(row.getType())) {
                switch (row.getStatus()) {
                    case "SUCCESS" -> {
                        depositSuccess++;
                        if (row.getAmountVnd() != null) {
                            successfulDepositVnd = successfulDepositVnd.add(row.getAmountVnd());
                        }
                    }
                    case "FAILED" -> depositFailed++;
                    case "EXPIRED" -> depositExpired++;
                    default -> depositPending++;
                }
            }
            if ("withdraw".equals(row.getType()) && row.getAmountChip() != null) {
                withdrawChip += row.getAmountChip();
            }
            if ("refund".equals(row.getType()) && row.getAmountChip() != null) {
                refundChip += row.getAmountChip();
            }
        }

        summary.setDepositVnd(successfulDepositVnd);
        summary.setWithdrawChip(withdrawChip);
        summary.setRefundChip(refundChip);
        summary.setDepositSuccessCount(depositSuccess);
        summary.setDepositPendingCount(depositPending);
        summary.setDepositFailedCount(depositFailed);
        summary.setDepositExpiredCount(depositExpired);
        return summary;
    }

    private List<TransactionHistoryVm.FilterOption> buildStatusOptions(String tab) {
        List<TransactionHistoryVm.FilterOption> options = new ArrayList<>();
        options.add(new TransactionHistoryVm.FilterOption("ALL", "Tất cả"));

        if ("deposit".equals(tab) || "all".equals(tab)) {
            options.add(new TransactionHistoryVm.FilterOption("PENDING", "Chờ thanh toán"));
            options.add(new TransactionHistoryVm.FilterOption("SUCCESS", "Nạp thành công"));
            options.add(new TransactionHistoryVm.FilterOption("FAILED", "Nạp thất bại"));
            options.add(new TransactionHistoryVm.FilterOption("EXPIRED", "Đã hết hạn"));
        }
        if ("withdraw".equals(tab) || "all".equals(tab)) {
            options.add(new TransactionHistoryVm.FilterOption("PENDING_REVIEW", "Đang xử lý"));
            options.add(new TransactionHistoryVm.FilterOption("APPROVED", "Đã duyệt"));
            options.add(new TransactionHistoryVm.FilterOption("PAID", "Rút thành công"));
            options.add(new TransactionHistoryVm.FilterOption("REJECTED", "Từ chối rút"));
        }
        if ("refund".equals(tab)) {
            options.add(new TransactionHistoryVm.FilterOption("LOCKED", "Hoàn trả đang cần cược"));
            options.add(new TransactionHistoryVm.FilterOption("COMPLETED", "Hoàn trả đã đủ cược"));
            options.add(new TransactionHistoryVm.FilterOption("REJECTED", "Hoàn do từ chối rút"));
            options.add(new TransactionHistoryVm.FilterOption("FAILED", "Hoàn do lỗi rút"));
            options.add(new TransactionHistoryVm.FilterOption("CANCELLED", "Hoàn do hủy rút"));
        }
        return options;
    }

    private String normalizeTab(String tab) {
        if (tab == null) {
            return "all";
        }
        String normalized = tab.trim().toLowerCase(Locale.ROOT);
        return List.of("all", "deposit", "withdraw", "refund").contains(normalized) ? normalized : "all";
    }

    private String normalizeRange(String range) {
        if (range == null) {
            return "today";
        }
        String normalized = range.trim().toLowerCase(Locale.ROOT);
        return List.of("today", "yesterday", "7days", "custom").contains(normalized) ? normalized : "today";
    }

    private LocalDateTime resolveFrom(String range, String from) {
        LocalDate now = LocalDate.now();
        return switch (range) {
            case "yesterday" -> now.minusDays(1).atStartOfDay();
            case "7days" -> now.minusDays(6).atStartOfDay();
            case "custom" -> parseDate(from, now).atStartOfDay();
            default -> now.atStartOfDay();
        };
    }

    private LocalDateTime resolveTo(String range, String from, String to) {
        LocalDate now = LocalDate.now();
        return switch (range) {
            case "yesterday" -> now.minusDays(1).atTime(LocalTime.MAX);
            case "7days" -> now.atTime(LocalTime.MAX);
            case "custom" -> parseDate(to, parseDate(from, now)).atTime(LocalTime.MAX);
            default -> now.atTime(LocalTime.MAX);
        };
    }

    private LocalDate parseDate(String text, LocalDate fallback) {
        try {
            return text == null || text.isBlank() ? fallback : LocalDate.parse(text, DATE_FMT);
        } catch (Exception ignored) {
            return fallback;
        }
    }

    private boolean within(LocalDateTime value, LocalDateTime fromAt, LocalDateTime toAt) {
        return value != null && !value.isBefore(fromAt) && !value.isAfter(toAt);
    }

    private boolean matchDepositKeyword(DepositOrderEntity deposit, String q) {
        return q == null || q.isBlank()
                || contains(deposit.getOrderCode(), q)
                || contains(deposit.getGateway(), q)
                || contains(deposit.getBankCode(), q)
                || contains(deposit.getVnpTransactionNo(), q)
                || (deposit.getDepositPackage() != null && contains(deposit.getDepositPackage().getName(), q))
                || (deposit.getSelectedPromotion() != null && contains(deposit.getSelectedPromotion().getName(), q))
                || (deposit.getAmount() != null && deposit.getAmount().toPlainString().contains(q));
    }

    private boolean matchWithdrawKeyword(WithdrawRequestEntity withdraw, String q) {
        return q == null || q.isBlank()
                || contains(String.valueOf(withdraw.getId()), q)
                || contains(withdraw.getBankName(), q)
                || contains(withdraw.getBankCode(), q)
                || contains(withdraw.getBankAccountNo(), q)
                || contains(withdraw.getBankAccountName(), q)
                || contains(withdraw.getNote(), q)
                || (withdraw.getAmountChip() != null && String.valueOf(withdraw.getAmountChip()).contains(q));
    }

    private boolean contains(String source, String q) {
        return source != null && source.toLowerCase(Locale.ROOT).contains(q);
    }

    private boolean matchDepositStatus(String actual, String filter, String tab) {
        if ("refund".equals(tab) || "withdraw".equals(tab)) {
            return false;
        }
        return "ALL".equals(filter) || Objects.equals(nullSafe(actual), filter);
    }

    private boolean matchWithdrawStatus(String actual, String filter, boolean refundMode, String tab) {
        if ("all".equals(tab) && List.of("PENDING", "SUCCESS", "FAILED", "EXPIRED").contains(filter)) {
            return false;
        }
        if (refundMode) {
            return "ALL".equals(filter) || Objects.equals(nullSafe(actual), filter);
        }
        if ("refund".equals(tab)) {
            return false;
        }
        return "ALL".equals(filter) || Objects.equals(nullSafe(actual), filter);
    }

    private boolean isRefundStatus(String status) {
        String normalized = nullSafe(status);
        return "REJECTED".equals(normalized) || "FAILED".equals(normalized) || "CANCELLED".equals(normalized);
    }

    private String nullSafe(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }

    private TransactionHistoryVm.Row toDepositRow(DepositOrderEntity deposit, PromotionClaimEntity claim) {
        TransactionHistoryVm.Row row = new TransactionHistoryVm.Row();
        String status = nullSafe(deposit.getStatus());
        DepositPackageEntity depositPackage = deposit.getDepositPackage();

        long baseChip = depositPackage != null
                ? nvl(depositPackage.getChipAmount())
                : (deposit.getAmount() == null ? 0L : deposit.getAmount().longValue() / 1000L);
        long packageBonus = depositPackage == null ? 0L : nvl(depositPackage.getBonusChip());
        Long promoBonus = claim == null ? null : nvl(claim.getGrantedChip());
        long totalReceived = "SUCCESS".equals(status)
                ? baseChip + packageBonus + (promoBonus == null ? 0L : promoBonus)
                : 0L;

        row.setType("deposit");
        row.setTypeLabel("Nạp tiền");
        row.setIconText("N");
        row.setStatus(status);
        row.setStatusLabel(depositStatusLabel(status));
        row.setStatusClass(depositStatusClass(status));
        row.setStatusDescription(depositStatusDescription(status));
        row.setRefNo(deposit.getOrderCode() == null ? ("DEP-" + deposit.getId()) : deposit.getOrderCode());
        row.setSubtitle(buildDepositSubtitle(deposit));
        row.setAmountVnd(deposit.getAmount());
        row.setAmountDisplay(formatMoney(deposit.getAmount()) + "đ");
        row.setMetaRight("Nạp");
        row.setCreatedAt(deposit.getCreatedAt());

        row.setOrderId(deposit.getId());
        row.setCompletedAt(deposit.getCompletedAt());
        row.setPayDate(deposit.getPayDate());
        row.setGateway(defaultText(deposit.getGateway(), "VNPAY_SANDBOX"));
        row.setBankCode(defaultText(deposit.getBankCode(), "Chưa có"));
        row.setGatewayTransactionNo(defaultText(deposit.getVnpTransactionNo(), "Chưa có"));
        row.setPackageName(depositPackage == null ? "Số tiền tự nhập" : depositPackage.getName());
        row.setPackageCode(depositPackage == null ? "CUSTOM" : depositPackage.getCode());
        row.setPromotionName(deposit.getSelectedPromotion() == null
                ? "Không chọn khuyến mãi"
                : deposit.getSelectedPromotion().getName());
        row.setPromotionCode(deposit.getSelectedPromotion() == null
                ? "NONE"
                : deposit.getSelectedPromotion().getCode());
        row.setBaseChip(baseChip);
        row.setPackageBonusChip(packageBonus);
        row.setPromotionBonusChip(promoBonus);
        row.setTotalReceivedChip(totalReceived);
        row.setPaymentStepClass(paymentStepClass(status));
        row.setWalletStepClass(walletStepClass(status));
        return row;
    }

    private String buildDepositSubtitle(DepositOrderEntity deposit) {
        List<String> parts = new ArrayList<>();
        parts.add(defaultText(deposit.getGateway(), "Cổng nạp"));
        if (deposit.getBankCode() != null && !deposit.getBankCode().isBlank()) {
            parts.add(deposit.getBankCode());
        }
        if (deposit.getSelectedPromotion() != null) {
            parts.add(deposit.getSelectedPromotion().getName());
        }
        return String.join(" • ", parts);
    }

    private TransactionHistoryVm.Row toWithdrawRow(WithdrawRequestEntity withdraw) {
        TransactionHistoryVm.Row row = new TransactionHistoryVm.Row();
        row.setType("withdraw");
        row.setTypeLabel("Rút tiền");
        row.setIconText("R");
        row.setStatus(nullSafe(withdraw.getStatus()));
        row.setStatusLabel(withdrawStatusLabel(withdraw.getStatus()));
        row.setStatusClass(withdrawStatusClass(withdraw.getStatus()));
        row.setRefNo("WD-" + withdraw.getId());
        row.setSubtitle(buildWithdrawSubtitle(withdraw));
        row.setAmountChip(withdraw.getAmountChip());
        row.setAmountDisplay(formatLong(withdraw.getAmountChip()) + " CHIP");
        row.setMetaRight("Rút");
        row.setCreatedAt(withdraw.getCreatedAt());
        return row;
    }

    private TransactionHistoryVm.Row toRefundRow(WithdrawRequestEntity withdraw) {
        TransactionHistoryVm.Row row = new TransactionHistoryVm.Row();
        row.setType("refund");
        row.setTypeLabel("Hoàn trả");
        row.setIconText("H");
        row.setStatus(nullSafe(withdraw.getStatus()));
        row.setStatusLabel(refundStatusLabel(withdraw.getStatus()));
        row.setStatusClass("is-refund");
        row.setRefNo("RF-" + withdraw.getId());
        row.setSubtitle("Hoàn về ví do lệnh rút không thành công"
                + (withdraw.getBankName() != null ? " • " + withdraw.getBankName() : ""));
        row.setAmountChip(withdraw.getAmountChip());
        row.setAmountDisplay(formatLong(withdraw.getAmountChip()) + " CHIP");
        row.setMetaRight("Hoàn");
        row.setCreatedAt(withdraw.getCreatedAt());
        return row;
    }

    private TransactionHistoryVm.Row toCashbackRow(PromotionClaimEntity claim) {
        TransactionHistoryVm.Row row = new TransactionHistoryVm.Row();
        String gameName = resolveGameName(claim.getRefId());
        long required = claim.getRequiredWager() == null ? 0L : claim.getRequiredWager();
        long current = claim.getCurrentWager() == null ? 0L : Math.min(claim.getCurrentWager(), required);
        long remaining = Math.max(0L, required - current);
        row.setType("refund");
        row.setTypeLabel("Hoàn trả game");
        row.setIconText("H");
        row.setStatus(claim.getWageringStatus());
        row.setStatusLabel(remaining <= 0L ? "Đã đủ cược hoàn trả" : "Cần cược thêm " + formatLong(remaining) + " CHIP");
        row.setStatusClass(remaining <= 0L ? "is-success" : "is-refund");
        row.setRefNo("CB-" + claim.getId());
        row.setSubtitle(gameName + " • Chỉ cược tại đúng game này mới được tính");
        row.setAmountChip(claim.getGrantedChip());
        row.setAmountDisplay("+" + formatLong(claim.getGrantedChip()) + " CHIP");
        row.setMetaRight("Hoàn trả");
        row.setCreatedAt(claim.getClaimAt());
        return row;
    }

    private boolean matchCashbackStatus(PromotionClaimEntity claim, String filter) {
        return filter == null || filter.isBlank() || "ALL".equalsIgnoreCase(filter)
                || filter.equalsIgnoreCase(claim.getWageringStatus());
    }

    private boolean matchCashbackKeyword(PromotionClaimEntity claim, String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return true;
        }
        String promoName = claim.getPromotion() == null ? "" : nullSafe(claim.getPromotion().getName());
        String promoCode = claim.getPromotion() == null ? "" : nullSafe(claim.getPromotion().getCode());
        String gameName = resolveGameName(claim.getRefId());
        String haystack = (promoName + " " + promoCode + " " + gameName + " " + claim.getId()).toLowerCase(Locale.ROOT);
        return haystack.contains(keyword);
    }

    private String resolveGameName(Long gameId) {
        if (gameId == null) {
            return "Game không xác định";
        }
        try {
            Object value = coreEm.createNativeQuery("SELECT TOP 1 name FROM game.games WHERE id = ?")
                    .setParameter(1, gameId)
                    .getSingleResult();
            return value == null ? "Game #" + gameId : String.valueOf(value);
        } catch (Exception ex) {
            return "Game #" + gameId;
        }
    }

    private String buildWithdrawSubtitle(WithdrawRequestEntity withdraw) {
        StringBuilder subtitle = new StringBuilder();
        if (withdraw.getBankName() != null && !withdraw.getBankName().isBlank()) {
            subtitle.append(withdraw.getBankName());
        }
        if (withdraw.getBankAccountNo() != null && !withdraw.getBankAccountNo().isBlank()) {
            if (!subtitle.isEmpty()) {
                subtitle.append(" • ");
            }
            String accountNo = withdraw.getBankAccountNo();
            subtitle.append(accountNo.length() > 4 ? "****" + accountNo.substring(accountNo.length() - 4) : accountNo);
        }
        if (withdraw.getNote() != null && !withdraw.getNote().isBlank()) {
            if (!subtitle.isEmpty()) {
                subtitle.append(" • ");
            }
            subtitle.append(withdraw.getNote());
        }
        return subtitle.isEmpty() ? "Yêu cầu rút tiền" : subtitle.toString();
    }

    private String depositStatusLabel(String status) {
        return switch (nullSafe(status)) {
            case "SUCCESS" -> "Nạp thành công";
            case "FAILED" -> "Nạp thất bại";
            case "EXPIRED" -> "Đã hết hạn";
            default -> "Chờ thanh toán";
        };
    }

    private String depositStatusClass(String status) {
        return switch (nullSafe(status)) {
            case "SUCCESS" -> "is-success";
            case "FAILED" -> "is-danger";
            case "EXPIRED" -> "is-expired";
            default -> "is-pending";
        };
    }

    private String depositStatusDescription(String status) {
        return switch (nullSafe(status)) {
            case "SUCCESS" -> "VNPAY đã xác nhận giao dịch. CHIP gốc, thưởng gói và thưởng khuyến mãi hợp lệ đã được cộng vào ví.";
            case "FAILED" -> "Giao dịch bị từ chối, người dùng hủy thanh toán hoặc VNPAY trả về mã không thành công. Hệ thống không cộng CHIP.";
            case "EXPIRED" -> "Đơn đã quá 15 phút mà chưa được VNPAY xác nhận. Hệ thống đóng đơn và không cộng CHIP.";
            default -> "Đơn đã được tạo và đang chờ thanh toán trên VNPAY. Đơn tự hết hạn sau 15 phút nếu chưa có xác nhận.";
        };
    }

    private String paymentStepClass(String status) {
        return switch (nullSafe(status)) {
            case "SUCCESS" -> "is-done";
            case "FAILED" -> "is-failed";
            case "EXPIRED" -> "is-expired";
            default -> "is-current";
        };
    }

    private String walletStepClass(String status) {
        return "SUCCESS".equals(nullSafe(status)) ? "is-done" : "is-waiting";
    }

    private String withdrawStatusLabel(String status) {
        return switch (nullSafe(status)) {
            case "APPROVED" -> "Đã duyệt";
            case "PAID" -> "Rút thành công";
            case "REJECTED" -> "Từ chối rút";
            case "CANCELLED" -> "Hủy rút";
            default -> "Đang xử lý";
        };
    }

    private String withdrawStatusClass(String status) {
        return switch (nullSafe(status)) {
            case "PAID" -> "is-success";
            case "APPROVED" -> "is-approved";
            case "REJECTED" -> "is-danger";
            case "CANCELLED" -> "is-muted";
            default -> "is-pending";
        };
    }

    private String refundStatusLabel(String status) {
        return switch (nullSafe(status)) {
            case "REJECTED" -> "Hoàn do từ chối";
            case "FAILED" -> "Hoàn do lỗi";
            default -> "Hoàn do hủy";
        };
    }

    private String defaultText(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private long nvl(Long value) {
        return value == null ? 0L : value;
    }

    private String formatMoney(BigDecimal amount) {
        return amount == null ? "0" : String.format(Locale.US, "%,.0f", amount);
    }

    private String formatLong(Long value) {
        return value == null ? "0" : String.format(Locale.US, "%,d", value);
    }
}
