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
    public static class FilterOption {
        private String value;
        private String label;
        public FilterOption() {}
        public FilterOption(String value, String label) { this.value = value; this.label = label; }
        public String getValue() { return value; }
        public void setValue(String value) { this.value = value; }
        public String getLabel() { return label; }
        public void setLabel(String label) { this.label = label; }
    }
    public static class Row {
        private String type; private String typeLabel; private String iconText; private String status; private String statusLabel; private String statusClass; private String refNo; private String subtitle; private BigDecimal amountVnd; private Long amountChip; private String amountDisplay; private String metaRight; private LocalDateTime createdAt;
        public String getType() { return type; } public void setType(String type) { this.type = type; }
        public String getTypeLabel() { return typeLabel; } public void setTypeLabel(String typeLabel) { this.typeLabel = typeLabel; }
        public String getIconText() { return iconText; } public void setIconText(String iconText) { this.iconText = iconText; }
        public String getStatus() { return status; } public void setStatus(String status) { this.status = status; }
        public String getStatusLabel() { return statusLabel; } public void setStatusLabel(String statusLabel) { this.statusLabel = statusLabel; }
        public String getStatusClass() { return statusClass; } public void setStatusClass(String statusClass) { this.statusClass = statusClass; }
        public String getRefNo() { return refNo; } public void setRefNo(String refNo) { this.refNo = refNo; }
        public String getSubtitle() { return subtitle; } public void setSubtitle(String subtitle) { this.subtitle = subtitle; }
        public BigDecimal getAmountVnd() { return amountVnd; } public void setAmountVnd(BigDecimal amountVnd) { this.amountVnd = amountVnd; }
        public Long getAmountChip() { return amountChip; } public void setAmountChip(Long amountChip) { this.amountChip = amountChip; }
        public String getAmountDisplay() { return amountDisplay; } public void setAmountDisplay(String amountDisplay) { this.amountDisplay = amountDisplay; }
        public String getMetaRight() { return metaRight; } public void setMetaRight(String metaRight) { this.metaRight = metaRight; }
        public LocalDateTime getCreatedAt() { return createdAt; } public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    }
    public static class Summary {
        private long count; private BigDecimal depositVnd = BigDecimal.ZERO; private Long withdrawChip = 0L; private Long refundChip = 0L;
        public long getCount() { return count; } public void setCount(long count) { this.count = count; }
        public BigDecimal getDepositVnd() { return depositVnd; } public void setDepositVnd(BigDecimal depositVnd) { this.depositVnd = depositVnd; }
        public Long getWithdrawChip() { return withdrawChip; } public void setWithdrawChip(Long withdrawChip) { this.withdrawChip = withdrawChip; }
        public Long getRefundChip() { return refundChip; } public void setRefundChip(Long refundChip) { this.refundChip = refundChip; }
    }
}
