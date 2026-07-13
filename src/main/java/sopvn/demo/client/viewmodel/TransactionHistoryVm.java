package sopvn.demo.client.viewmodel;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class TransactionHistoryVm {
    private String tab;
    private String range;
    private String from;
    private String to;
    private String status;
    private String q;
    private List<FilterOption> statusOptions = new ArrayList<>();
    private List<Row> rows = new ArrayList<>();
    private Summary summary = new Summary();
    private int page = 1;
    private int size = 20;
    private long totalRows;
    private int totalPages = 1;
    private boolean hasPrev;
    private boolean hasNext;
    private int pageStart = 1;
    private int pageEnd = 1;
    private long fromRow;
    private long toRow;

    public String getTab() { return tab; }
    public void setTab(String tab) { this.tab = tab; }
    public String getRange() { return range; }
    public void setRange(String range) { this.range = range; }
    public String getFrom() { return from; }
    public void setFrom(String from) { this.from = from; }
    public String getTo() { return to; }
    public void setTo(String to) { this.to = to; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getQ() { return q; }
    public void setQ(String q) { this.q = q; }
    public List<FilterOption> getStatusOptions() { return statusOptions; }
    public void setStatusOptions(List<FilterOption> statusOptions) { this.statusOptions = statusOptions; }
    public List<Row> getRows() { return rows; }
    public void setRows(List<Row> rows) { this.rows = rows; }
    public Summary getSummary() { return summary; }
    public void setSummary(Summary summary) { this.summary = summary; }
    public int getPage() { return page; }
    public void setPage(int page) { this.page = page; }
    public int getSize() { return size; }
    public void setSize(int size) { this.size = size; }
    public long getTotalRows() { return totalRows; }
    public void setTotalRows(long totalRows) { this.totalRows = totalRows; }
    public int getTotalPages() { return totalPages; }
    public void setTotalPages(int totalPages) { this.totalPages = totalPages; }
    public boolean isHasPrev() { return hasPrev; }
    public void setHasPrev(boolean hasPrev) { this.hasPrev = hasPrev; }
    public boolean isHasNext() { return hasNext; }
    public void setHasNext(boolean hasNext) { this.hasNext = hasNext; }
    public int getPageStart() { return pageStart; }
    public void setPageStart(int pageStart) { this.pageStart = pageStart; }
    public int getPageEnd() { return pageEnd; }
    public void setPageEnd(int pageEnd) { this.pageEnd = pageEnd; }
    public long getFromRow() { return fromRow; }
    public void setFromRow(long fromRow) { this.fromRow = fromRow; }
    public long getToRow() { return toRow; }
    public void setToRow(long toRow) { this.toRow = toRow; }

    public static class FilterOption {
        private String value;
        private String label;

        public FilterOption() {}
        public FilterOption(String value, String label) {
            this.value = value;
            this.label = label;
        }

        public String getValue() { return value; }
        public void setValue(String value) { this.value = value; }
        public String getLabel() { return label; }
        public void setLabel(String label) { this.label = label; }
    }

    public static class Row {
        private String type;
        private String typeLabel;
        private String iconText;
        private String status;
        private String statusLabel;
        private String statusClass;
        private String statusDescription;
        private String refNo;
        private String subtitle;
        private BigDecimal amountVnd;
        private Long amountChip;
        private String amountDisplay;
        private String metaRight;
        private LocalDateTime createdAt;

        // Chi tiết riêng cho đơn nạp
        private Long orderId;
        private LocalDateTime completedAt;
        private LocalDateTime payDate;
        private String gateway;
        private String bankCode;
        private String gatewayTransactionNo;
        private String packageName;
        private String packageCode;
        private String promotionName;
        private String promotionCode;
        private Long baseChip;
        private Long packageBonusChip;
        private Long promotionBonusChip;
        private Long totalReceivedChip;
        private String paymentStepClass;
        private String walletStepClass;

        public String getType() { return type; }
        public void setType(String type) { this.type = type; }
        public String getTypeLabel() { return typeLabel; }
        public void setTypeLabel(String typeLabel) { this.typeLabel = typeLabel; }
        public String getIconText() { return iconText; }
        public void setIconText(String iconText) { this.iconText = iconText; }
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
        public String getStatusLabel() { return statusLabel; }
        public void setStatusLabel(String statusLabel) { this.statusLabel = statusLabel; }
        public String getStatusClass() { return statusClass; }
        public void setStatusClass(String statusClass) { this.statusClass = statusClass; }
        public String getStatusDescription() { return statusDescription; }
        public void setStatusDescription(String statusDescription) { this.statusDescription = statusDescription; }
        public String getRefNo() { return refNo; }
        public void setRefNo(String refNo) { this.refNo = refNo; }
        public String getSubtitle() { return subtitle; }
        public void setSubtitle(String subtitle) { this.subtitle = subtitle; }
        public BigDecimal getAmountVnd() { return amountVnd; }
        public void setAmountVnd(BigDecimal amountVnd) { this.amountVnd = amountVnd; }
        public Long getAmountChip() { return amountChip; }
        public void setAmountChip(Long amountChip) { this.amountChip = amountChip; }
        public String getAmountDisplay() { return amountDisplay; }
        public void setAmountDisplay(String amountDisplay) { this.amountDisplay = amountDisplay; }
        public String getMetaRight() { return metaRight; }
        public void setMetaRight(String metaRight) { this.metaRight = metaRight; }
        public LocalDateTime getCreatedAt() { return createdAt; }
        public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
        public Long getOrderId() { return orderId; }
        public void setOrderId(Long orderId) { this.orderId = orderId; }
        public LocalDateTime getCompletedAt() { return completedAt; }
        public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }
        public LocalDateTime getPayDate() { return payDate; }
        public void setPayDate(LocalDateTime payDate) { this.payDate = payDate; }
        public String getGateway() { return gateway; }
        public void setGateway(String gateway) { this.gateway = gateway; }
        public String getBankCode() { return bankCode; }
        public void setBankCode(String bankCode) { this.bankCode = bankCode; }
        public String getGatewayTransactionNo() { return gatewayTransactionNo; }
        public void setGatewayTransactionNo(String gatewayTransactionNo) { this.gatewayTransactionNo = gatewayTransactionNo; }
        public String getPackageName() { return packageName; }
        public void setPackageName(String packageName) { this.packageName = packageName; }
        public String getPackageCode() { return packageCode; }
        public void setPackageCode(String packageCode) { this.packageCode = packageCode; }
        public String getPromotionName() { return promotionName; }
        public void setPromotionName(String promotionName) { this.promotionName = promotionName; }
        public String getPromotionCode() { return promotionCode; }
        public void setPromotionCode(String promotionCode) { this.promotionCode = promotionCode; }
        public Long getBaseChip() { return baseChip; }
        public void setBaseChip(Long baseChip) { this.baseChip = baseChip; }
        public Long getPackageBonusChip() { return packageBonusChip; }
        public void setPackageBonusChip(Long packageBonusChip) { this.packageBonusChip = packageBonusChip; }
        public Long getPromotionBonusChip() { return promotionBonusChip; }
        public void setPromotionBonusChip(Long promotionBonusChip) { this.promotionBonusChip = promotionBonusChip; }
        public Long getTotalReceivedChip() { return totalReceivedChip; }
        public void setTotalReceivedChip(Long totalReceivedChip) { this.totalReceivedChip = totalReceivedChip; }
        public String getPaymentStepClass() { return paymentStepClass; }
        public void setPaymentStepClass(String paymentStepClass) { this.paymentStepClass = paymentStepClass; }
        public String getWalletStepClass() { return walletStepClass; }
        public void setWalletStepClass(String walletStepClass) { this.walletStepClass = walletStepClass; }
    }

    public static class Summary {
        private long count;
        private BigDecimal depositVnd = BigDecimal.ZERO;
        private Long withdrawChip = 0L;
        private Long refundChip = 0L;
        private long depositSuccessCount;
        private long depositPendingCount;
        private long depositFailedCount;
        private long depositExpiredCount;

        public long getCount() { return count; }
        public void setCount(long count) { this.count = count; }
        public BigDecimal getDepositVnd() { return depositVnd; }
        public void setDepositVnd(BigDecimal depositVnd) { this.depositVnd = depositVnd; }
        public Long getWithdrawChip() { return withdrawChip; }
        public void setWithdrawChip(Long withdrawChip) { this.withdrawChip = withdrawChip; }
        public Long getRefundChip() { return refundChip; }
        public void setRefundChip(Long refundChip) { this.refundChip = refundChip; }
        public long getDepositSuccessCount() { return depositSuccessCount; }
        public void setDepositSuccessCount(long depositSuccessCount) { this.depositSuccessCount = depositSuccessCount; }
        public long getDepositPendingCount() { return depositPendingCount; }
        public void setDepositPendingCount(long depositPendingCount) { this.depositPendingCount = depositPendingCount; }
        public long getDepositFailedCount() { return depositFailedCount; }
        public void setDepositFailedCount(long depositFailedCount) { this.depositFailedCount = depositFailedCount; }
        public long getDepositExpiredCount() { return depositExpiredCount; }
        public void setDepositExpiredCount(long depositExpiredCount) { this.depositExpiredCount = depositExpiredCount; }
    }
}
