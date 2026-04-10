package sopvn.demo.client.service;

import org.springframework.stereotype.Service;
import sopvn.demo.client.viewmodel.TransactionHistoryVm;
import sopvn.demo.payment.entity.DepositOrderEntity;
import sopvn.demo.payment.entity.WithdrawRequestEntity;
import sopvn.demo.payment.repository.DepositOrderRepository;
import sopvn.demo.payment.repository.WithdrawRequestRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class TransactionHistoryService {
    private final DepositOrderRepository depositOrderRepository;
    private final WithdrawRequestRepository withdrawRequestRepository;
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    public TransactionHistoryService(DepositOrderRepository depositOrderRepository, WithdrawRequestRepository withdrawRequestRepository) {
        this.depositOrderRepository = depositOrderRepository;
        this.withdrawRequestRepository = withdrawRequestRepository;
    }
    public TransactionHistoryVm build(Long uid, String tab, String range, String from, String to, String status, String q) {
        TransactionHistoryVm vm = new TransactionHistoryVm();
        vm.setTab(normalizeTab(tab)); vm.setRange(normalizeRange(range)); vm.setFrom(from); vm.setTo(to); vm.setStatus(status == null ? "ALL" : status.trim()); vm.setQ(q == null ? "" : q.trim()); vm.setStatusOptions(buildStatusOptions(vm.getTab()));
        LocalDateTime fromAt = resolveFrom(vm.getRange(), from); LocalDateTime toAt = resolveTo(vm.getRange(), from, to); String keyword = vm.getQ().toLowerCase(Locale.ROOT); String statusFilter = vm.getStatus().toUpperCase(Locale.ROOT);
        List<TransactionHistoryVm.Row> rows = new ArrayList<>();
        if ("all".equals(vm.getTab()) || "deposit".equals(vm.getTab())) {
            for (DepositOrderEntity d : depositOrderRepository.findAllByUser_IdOrderByCreatedAtDesc(uid)) {
                if (!within(d.getCreatedAt(), fromAt, toAt) || !matchDepositStatus(d.getStatus(), statusFilter, vm.getTab()) || !matchDepositKeyword(d, keyword)) continue; rows.add(toDepositRow(d));
            }
        }
        List<WithdrawRequestEntity> withdraws = withdrawRequestRepository.findAllByUser_IdOrderByCreatedAtDesc(uid);
        if ("all".equals(vm.getTab()) || "withdraw".equals(vm.getTab())) {
            for (WithdrawRequestEntity w : withdraws) {
                if (!within(w.getCreatedAt(), fromAt, toAt) || !matchWithdrawStatus(w.getStatus(), statusFilter, false, vm.getTab()) || !matchWithdrawKeyword(w, keyword)) continue; rows.add(toWithdrawRow(w));
            }
        }
        if ("refund".equals(vm.getTab())) {
            for (WithdrawRequestEntity w : withdraws) {
                if (!within(w.getCreatedAt(), fromAt, toAt) || !isRefundStatus(w.getStatus()) || !matchWithdrawStatus(w.getStatus(), statusFilter, true, vm.getTab()) || !matchWithdrawKeyword(w, keyword)) continue; rows.add(toRefundRow(w));
            }
        }
        rows = rows.stream().sorted(Comparator.comparing(TransactionHistoryVm.Row::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder()))).collect(Collectors.toList()); vm.setRows(rows);
        TransactionHistoryVm.Summary summary = new TransactionHistoryVm.Summary(); summary.setCount(rows.size()); BigDecimal depositVnd = BigDecimal.ZERO; long withdrawChip = 0; long refundChip = 0;
        for (TransactionHistoryVm.Row row : rows) { if ("deposit".equals(row.getType()) && row.getAmountVnd() != null) depositVnd = depositVnd.add(row.getAmountVnd()); if ("withdraw".equals(row.getType()) && row.getAmountChip() != null) withdrawChip += row.getAmountChip(); if ("refund".equals(row.getType()) && row.getAmountChip() != null) refundChip += row.getAmountChip(); }
        summary.setDepositVnd(depositVnd); summary.setWithdrawChip(withdrawChip); summary.setRefundChip(refundChip); vm.setSummary(summary); return vm;
    }
    private List<TransactionHistoryVm.FilterOption> buildStatusOptions(String tab) {
        List<TransactionHistoryVm.FilterOption> opts = new ArrayList<>(); opts.add(new TransactionHistoryVm.FilterOption("ALL", "Tất cả"));
        if ("deposit".equals(tab) || "all".equals(tab)) { opts.add(new TransactionHistoryVm.FilterOption("PENDING", "Chờ thanh toán")); opts.add(new TransactionHistoryVm.FilterOption("SUCCESS", "Nạp thành công")); opts.add(new TransactionHistoryVm.FilterOption("FAILED", "Nạp thất bại")); opts.add(new TransactionHistoryVm.FilterOption("CANCELLED", "Đã hủy")); }
        if ("withdraw".equals(tab) || "all".equals(tab)) { opts.add(new TransactionHistoryVm.FilterOption("PENDING_REVIEW", "Đang xử lý")); opts.add(new TransactionHistoryVm.FilterOption("APPROVED", "Đã duyệt")); opts.add(new TransactionHistoryVm.FilterOption("PAID", "Rút thành công")); opts.add(new TransactionHistoryVm.FilterOption("REJECTED", "Từ chối rút")); }
        if ("refund".equals(tab)) { opts.add(new TransactionHistoryVm.FilterOption("REJECTED", "Hoàn do từ chối")); opts.add(new TransactionHistoryVm.FilterOption("FAILED", "Hoàn do lỗi")); opts.add(new TransactionHistoryVm.FilterOption("CANCELLED", "Hoàn do hủy")); }
        return opts;
    }
    private String normalizeTab(String tab) { if (tab == null) return "all"; String t = tab.trim().toLowerCase(Locale.ROOT); return List.of("all", "deposit", "withdraw", "refund").contains(t) ? t : "all"; }
    private String normalizeRange(String range) { if (range == null) return "today"; String r = range.trim().toLowerCase(Locale.ROOT); return List.of("today", "yesterday", "7days", "custom").contains(r) ? r : "today"; }
    private LocalDateTime resolveFrom(String range, String from) { LocalDate now = LocalDate.now(); return switch (range) { case "yesterday" -> now.minusDays(1).atStartOfDay(); case "7days" -> now.minusDays(6).atStartOfDay(); case "custom" -> parseDate(from, now).atStartOfDay(); default -> now.atStartOfDay(); }; }
    private LocalDateTime resolveTo(String range, String from, String to) { LocalDate now = LocalDate.now(); return switch (range) { case "yesterday" -> now.minusDays(1).atTime(LocalTime.MAX); case "7days" -> now.atTime(LocalTime.MAX); case "custom" -> parseDate(to, parseDate(from, now)).atTime(LocalTime.MAX); default -> now.atTime(LocalTime.MAX); }; }
    private LocalDate parseDate(String text, LocalDate fallback) { try { return text == null || text.isBlank() ? fallback : LocalDate.parse(text, DATE_FMT); } catch (Exception ex) { return fallback; } }
    private boolean within(LocalDateTime value, LocalDateTime fromAt, LocalDateTime toAt) { return value != null && !value.isBefore(fromAt) && !value.isAfter(toAt); }
    private boolean matchDepositKeyword(DepositOrderEntity d, String q) { return q == null || q.isBlank() || contains(d.getOrderCode(), q) || contains(d.getGateway(), q) || contains(d.getBankCode(), q) || (d.getAmount() != null && d.getAmount().toPlainString().contains(q)); }
    private boolean matchWithdrawKeyword(WithdrawRequestEntity w, String q) { return q == null || q.isBlank() || contains(String.valueOf(w.getId()), q) || contains(w.getBankName(), q) || contains(w.getBankCode(), q) || contains(w.getBankAccountNo(), q) || contains(w.getBankAccountName(), q) || contains(w.getNote(), q) || (w.getAmountChip() != null && String.valueOf(w.getAmountChip()).contains(q)); }
    private boolean contains(String src, String q) { return src != null && src.toLowerCase(Locale.ROOT).contains(q); }
    private boolean matchDepositStatus(String actual, String filter, String tab) { if ("refund".equals(tab) || "withdraw".equals(tab)) return false; return "ALL".equals(filter) || Objects.equals(nullSafe(actual), filter); }
    private boolean matchWithdrawStatus(String actual, String filter, boolean refundMode, String tab) { if ("all".equals(tab) && List.of("PENDING", "SUCCESS", "FAILED", "CANCELLED").contains(filter)) return false; if (refundMode) return "ALL".equals(filter) || Objects.equals(nullSafe(actual), filter); if ("refund".equals(tab)) return false; return "ALL".equals(filter) || Objects.equals(nullSafe(actual), filter); }
    private boolean isRefundStatus(String status) { String s = nullSafe(status); return "REJECTED".equals(s) || "FAILED".equals(s) || "CANCELLED".equals(s); }
    private String nullSafe(String s) { return s == null ? "" : s.trim().toUpperCase(Locale.ROOT); }
    private TransactionHistoryVm.Row toDepositRow(DepositOrderEntity d) { TransactionHistoryVm.Row row = new TransactionHistoryVm.Row(); row.setType("deposit"); row.setTypeLabel("Nạp tiền"); row.setIconText("N"); row.setStatus(nullSafe(d.getStatus())); row.setStatusLabel(depositStatusLabel(d.getStatus())); row.setStatusClass(depositStatusClass(d.getStatus())); row.setRefNo(d.getOrderCode() == null ? ("DEP-" + d.getId()) : d.getOrderCode()); row.setSubtitle((d.getGateway() == null ? "Cổng nạp" : d.getGateway()) + (d.getBankCode() != null ? " • " + d.getBankCode() : "")); row.setAmountVnd(d.getAmount()); row.setAmountDisplay(formatMoney(d.getAmount()) + "đ"); row.setMetaRight("Nạp"); row.setCreatedAt(d.getCreatedAt()); return row; }
    private TransactionHistoryVm.Row toWithdrawRow(WithdrawRequestEntity w) { TransactionHistoryVm.Row row = new TransactionHistoryVm.Row(); row.setType("withdraw"); row.setTypeLabel("Rút tiền"); row.setIconText("R"); row.setStatus(nullSafe(w.getStatus())); row.setStatusLabel(withdrawStatusLabel(w.getStatus())); row.setStatusClass(withdrawStatusClass(w.getStatus())); row.setRefNo("WD-" + w.getId()); row.setSubtitle(buildWithdrawSubtitle(w)); row.setAmountChip(w.getAmountChip()); row.setAmountDisplay(formatLong(w.getAmountChip()) + " CHIP"); row.setMetaRight("Rút"); row.setCreatedAt(w.getCreatedAt()); return row; }
    private TransactionHistoryVm.Row toRefundRow(WithdrawRequestEntity w) { TransactionHistoryVm.Row row = new TransactionHistoryVm.Row(); row.setType("refund"); row.setTypeLabel("Hoàn trả"); row.setIconText("H"); row.setStatus(nullSafe(w.getStatus())); row.setStatusLabel(refundStatusLabel(w.getStatus())); row.setStatusClass("is-refund"); row.setRefNo("RF-" + w.getId()); row.setSubtitle("Hoàn về ví do lệnh rút không thành công" + (w.getBankName() != null ? " • " + w.getBankName() : "")); row.setAmountChip(w.getAmountChip()); row.setAmountDisplay(formatLong(w.getAmountChip()) + " CHIP"); row.setMetaRight("Hoàn"); row.setCreatedAt(w.getCreatedAt()); return row; }
    private String buildWithdrawSubtitle(WithdrawRequestEntity w) { StringBuilder sb = new StringBuilder(); if (w.getBankName() != null && !w.getBankName().isBlank()) sb.append(w.getBankName()); if (w.getBankAccountNo() != null && !w.getBankAccountNo().isBlank()) { if (sb.length() > 0) sb.append(" • "); String no = w.getBankAccountNo(); sb.append(no.length() > 4 ? "****" + no.substring(no.length() - 4) : no); } if (w.getNote() != null && !w.getNote().isBlank()) { if (sb.length() > 0) sb.append(" • "); sb.append(w.getNote()); } return sb.length() == 0 ? "Yêu cầu rút tiền" : sb.toString(); }
    private String depositStatusLabel(String status) { return switch (nullSafe(status)) { case "SUCCESS" -> "Nạp thành công"; case "FAILED" -> "Nạp thất bại"; case "CANCELLED" -> "Đã hủy"; default -> "Chờ thanh toán"; }; }
    private String depositStatusClass(String status) { return switch (nullSafe(status)) { case "SUCCESS" -> "is-success"; case "FAILED" -> "is-danger"; case "CANCELLED" -> "is-muted"; default -> "is-pending"; }; }
    private String withdrawStatusLabel(String status) { return switch (nullSafe(status)) { case "APPROVED" -> "Đã duyệt"; case "PAID" -> "Rút thành công"; case "REJECTED" -> "Từ chối rút"; case "CANCELLED" -> "Hủy rút"; default -> "Đang xử lý"; }; }
    private String withdrawStatusClass(String status) { return switch (nullSafe(status)) { case "PAID" -> "is-success"; case "APPROVED" -> "is-approved"; case "REJECTED" -> "is-danger"; case "CANCELLED" -> "is-muted"; default -> "is-pending"; }; }
    private String refundStatusLabel(String status) { return switch (nullSafe(status)) { case "REJECTED" -> "Hoàn do từ chối"; case "FAILED" -> "Hoàn do lỗi"; default -> "Hoàn do hủy"; }; }
    private String formatMoney(BigDecimal amount) { return amount == null ? "0" : String.format(Locale.US, "%,.0f", amount); }
    private String formatLong(Long value) { return value == null ? "0" : String.format(Locale.US, "%,d", value); }
}
