package sopvn.demo.client.viewmodel;

import java.util.List;

public class SecurityHistoryVm {
    private final List<SecurityEventRowVm> rows;
    private final String type;
    private final String q;
    private final int page;
    private final int size;
    private final long totalRows;
    private final int totalPages;
    private final long loginCount;
    private final long registerCount;
    private final long passwordCount;
    private final long otherCount;

    public SecurityHistoryVm(List<SecurityEventRowVm> rows,
                             String type,
                             String q,
                             int page,
                             int size,
                             long totalRows,
                             int totalPages,
                             long loginCount,
                             long registerCount,
                             long passwordCount,
                             long otherCount) {
        this.rows = rows;
        this.type = type;
        this.q = q;
        this.page = page;
        this.size = size;
        this.totalRows = totalRows;
        this.totalPages = totalPages;
        this.loginCount = loginCount;
        this.registerCount = registerCount;
        this.passwordCount = passwordCount;
        this.otherCount = otherCount;
    }

    public List<SecurityEventRowVm> getRows() { return rows; }
    public String getType() { return type; }
    public String getQ() { return q; }
    public int getPage() { return page; }
    public int getSize() { return size; }
    public long getTotalRows() { return totalRows; }
    public int getTotalPages() { return totalPages; }
    public long getLoginCount() { return loginCount; }
    public long getRegisterCount() { return registerCount; }
    public long getPasswordCount() { return passwordCount; }
    public long getOtherCount() { return otherCount; }

    public boolean isHasPrev() { return page > 1; }
    public boolean isHasNext() { return page < totalPages; }
    public int getPrevPage() { return Math.max(1, page - 1); }
    public int getNextPage() { return Math.min(totalPages, page + 1); }
}