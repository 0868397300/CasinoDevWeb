package sopvn.demo.admin.service;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sopvn.demo.admin.entity.AuditLogEntity;
import sopvn.demo.admin.repository.AuditLogRepository;
import sopvn.demo.core.repository.UserRepository;
import sopvn.demo.payment.entity.DepositOrderEntity;
import sopvn.demo.payment.entity.WithdrawRequestEntity;
import sopvn.demo.payment.repository.DepositOrderRepository;
import sopvn.demo.payment.repository.WithdrawRequestRepository;
import sopvn.demo.promo.entity.PromotionClaimEntity;
import sopvn.demo.promo.repository.PromotionClaimRepository;
import sopvn.demo.risk.repository.RiskCaseRepository;
import sopvn.demo.support.repository.SupportTicketRepository;
import sopvn.demo.wallet.entity.WalletEntity;
import sopvn.demo.wallet.repository.WalletRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class AdminDashboardService {

    private final DepositOrderRepository depositOrderRepository;
    private final WithdrawRequestRepository withdrawRequestRepository;
    private final WalletRepository walletRepository;
    private final PromotionClaimRepository promotionClaimRepository;
    private final RiskCaseRepository riskCaseRepository;
    private final SupportTicketRepository supportTicketRepository;
    private final AuditLogRepository auditLogRepository;
    private final UserRepository userRepository;

    public AdminDashboardService(DepositOrderRepository depositOrderRepository,
                                 WithdrawRequestRepository withdrawRequestRepository,
                                 WalletRepository walletRepository,
                                 PromotionClaimRepository promotionClaimRepository,
                                 RiskCaseRepository riskCaseRepository,
                                 SupportTicketRepository supportTicketRepository,
                                 AuditLogRepository auditLogRepository,
                                 UserRepository userRepository) {
        this.depositOrderRepository = depositOrderRepository;
        this.withdrawRequestRepository = withdrawRequestRepository;
        this.walletRepository = walletRepository;
        this.promotionClaimRepository = promotionClaimRepository;
        this.riskCaseRepository = riskCaseRepository;
        this.supportTicketRepository = supportTicketRepository;
        this.auditLogRepository = auditLogRepository;
        this.userRepository = userRepository;
    }

    public Map<String, Object> getDashboardData() {
        Map<String, Object> data = new HashMap<>();

        // 1. Chỉ số tài chính & ví (Cards chính)
        Long totalUsers = userRepository.count();
        data.put("totalUsers", totalUsers != null ? totalUsers : 0L);
        BigDecimal totalDeposit = depositOrderRepository.sumTotalDepositAmount();
        data.put("totalDeposit", totalDeposit != null ? totalDeposit : BigDecimal.ZERO);

        Long totalWithdraw = withdrawRequestRepository.sumTotalWithdrawChips();
        data.put("totalWithdraw", totalWithdraw != null ? totalWithdraw : 0L);

        Long totalAvailableBalance = walletRepository.sumTotalAvailable();
        data.put("totalAvailableBalance", totalAvailableBalance != null ? totalAvailableBalance : 0L);

        Long totalHeldBalance = walletRepository.sumTotalHeld();
        data.put("totalHeldBalance", totalHeldBalance != null ? totalHeldBalance : 0L);

        Long totalPromoGranted = promotionClaimRepository.sumTotalChipGranted();
        data.put("totalPromoGranted", totalPromoGranted != null ? totalPromoGranted : 0L);

        // 2. Trạng thái vận hành & rủi ro (Operational Indicators)
        Long pendingWithdrawCount = withdrawRequestRepository.countByStatus("PENDING_REVIEW");
        data.put("pendingWithdrawCount", pendingWithdrawCount != null ? pendingWithdrawCount : 0L);

        Long openTicketsCount = supportTicketRepository.countByStatus("OPEN");
        data.put("openTicketsCount", openTicketsCount != null ? openTicketsCount : 0L);

        Long openRiskCasesCount = riskCaseRepository.countByStatus("OPEN");
        data.put("openRiskCasesCount", openRiskCasesCount != null ? openRiskCasesCount : 0L);

        LocalDateTime startOfToday = LocalDate.now().atStartOfDay();
        LocalDateTime endOfToday = LocalDate.now().atTime(LocalTime.MAX);
        Long todayAuditLogCount = auditLogRepository.countByCreatedAtBetween(startOfToday, endOfToday);
        data.put("todayAuditLogCount", todayAuditLogCount != null ? todayAuditLogCount : 0L);

        // 3. Biểu đồ Chart.js Động (7 ngày gần nhất)
        List<String> chartLabels = new ArrayList<>();
        List<BigDecimal> dailyDeposits = new ArrayList<>();
        List<Long> dailyWithdraws = new ArrayList<>();
        List<Long> dailyPromos = new ArrayList<>();

        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd/MM");
        LocalDate today = LocalDate.now();

        for (int i = 6; i >= 0; i--) {
            LocalDate date = today.minusDays(i);
            chartLabels.add(date.format(formatter));

            LocalDateTime startOfDay = date.atStartOfDay();
            LocalDateTime endOfDay = date.atTime(LocalTime.MAX);

            BigDecimal depSum = depositOrderRepository.sumAmountByStatusAndCompletedAtBetween("SUCCESS", startOfDay, endOfDay);
            dailyDeposits.add(depSum != null ? depSum : BigDecimal.ZERO);

            Long witSum = withdrawRequestRepository.sumAmountChipByStatusAndDecidedAtBetween("PAID", startOfDay, endOfDay);
            dailyWithdraws.add(witSum != null ? witSum : 0L);

            Long proSum = promotionClaimRepository.sumGrantedChipByClaimAtBetween(startOfDay, endOfDay);
            dailyPromos.add(proSum != null ? proSum : 0L);
        }

        data.put("chartLabels", chartLabels);
        data.put("dailyDeposits", dailyDeposits);
        data.put("dailyWithdraws", dailyWithdraws);
        data.put("dailyPromos", dailyPromos);

        // 4. Các Bảng Dữ Liệu
        PageRequest topFive = PageRequest.of(0, 5);

        List<WalletEntity> top5Wallets = walletRepository.findTop5Wallets(topFive);
        data.put("top5Wallets", top5Wallets);

        List<DepositOrderEntity> top5Deposits = depositOrderRepository.findTop5Deposits(topFive);
        data.put("top5Deposits", top5Deposits);

        List<WithdrawRequestEntity> top5Withdraws = withdrawRequestRepository.findTop5Withdraws(topFive);
        data.put("top5Withdraws", top5Withdraws);

        List<PromotionClaimEntity> top5Claims = promotionClaimRepository.findTop5Claims(topFive);
        data.put("top5Claims", top5Claims);

        List<AuditLogEntity> top5AuditLogs = auditLogRepository.findTop5AuditLogs(topFive);
        data.put("top5AuditLogs", top5AuditLogs);

        return data;
    }
}
