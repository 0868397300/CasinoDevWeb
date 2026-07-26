package sopvn.demo.client.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import sopvn.demo.auth.session.AuthSession;
import sopvn.demo.client.service.AccountSecurityService;
import sopvn.demo.client.service.ActiveSessionRegistry;
import sopvn.demo.client.service.BetHistoryService;
import sopvn.demo.client.service.LeaderboardRewardService;
import sopvn.demo.client.service.MyCenterService;
import sopvn.demo.client.service.SecurityHistoryService;
import sopvn.demo.client.service.TransactionHistoryService;
import sopvn.demo.client.service.UserDeviceService;
import sopvn.demo.client.service.UserFavoriteGameService;
import sopvn.demo.client.service.VipCenterService;
import sopvn.demo.core.service.OtpService;
import sopvn.demo.payment.service.DepositOrderLifecycleService;
import sopvn.demo.payment.service.ClientDepositService;
import sopvn.demo.payment.service.WithdrawClientService;
import sopvn.demo.promo.service.PromotionPageService;
import sopvn.demo.promo.service.MissionRewardService;
import sopvn.demo.promo.service.CashbackRewardService;
import sopvn.demo.support.service.SupportCenterService;

import java.util.List;
import java.util.UUID;

@Controller
public class MyCenterController {

    private final MyCenterService myCenterService;
    private final BetHistoryService betHistoryService;
    private final VipCenterService vipCenterService;
    private final PromotionPageService promotionPageService;
    private final WithdrawClientService withdrawClientService;
    private final TransactionHistoryService transactionHistoryService;
    private final SecurityHistoryService securityHistoryService;
    private final UserDeviceService userDeviceService;
    private final ActiveSessionRegistry activeSessionRegistry;
    private final OtpService otpService;
    private final AccountSecurityService accountSecurityService;
    private final UserFavoriteGameService userFavoriteGameService;
    private final SupportCenterService supportCenterService;
    private final LeaderboardRewardService leaderboardRewardService;
    private final MissionRewardService missionRewardService;
    private final CashbackRewardService cashbackRewardService;
    private final DepositOrderLifecycleService depositOrderLifecycleService;
    private final ClientDepositService clientDepositService;

    public MyCenterController(MyCenterService myCenterService,
                              BetHistoryService betHistoryService,
                              VipCenterService vipCenterService,
                              PromotionPageService promotionPageService,
                              WithdrawClientService withdrawClientService,
                              TransactionHistoryService transactionHistoryService,
                              SecurityHistoryService securityHistoryService,
                              UserDeviceService userDeviceService,
                              ActiveSessionRegistry activeSessionRegistry,
                              OtpService otpService,
                              AccountSecurityService accountSecurityService,
                              UserFavoriteGameService userFavoriteGameService,
                              SupportCenterService supportCenterService,
                              LeaderboardRewardService leaderboardRewardService,
                              MissionRewardService missionRewardService,
                              CashbackRewardService cashbackRewardService,
                              DepositOrderLifecycleService depositOrderLifecycleService,
                              ClientDepositService clientDepositService) {
        this.myCenterService = myCenterService;
        this.betHistoryService = betHistoryService;
        this.vipCenterService = vipCenterService;
        this.promotionPageService = promotionPageService;
        this.withdrawClientService = withdrawClientService;
        this.transactionHistoryService = transactionHistoryService;
        this.securityHistoryService = securityHistoryService;
        this.userDeviceService = userDeviceService;
        this.activeSessionRegistry = activeSessionRegistry;
        this.otpService = otpService;
        this.accountSecurityService = accountSecurityService;
        this.userFavoriteGameService = userFavoriteGameService;
        this.supportCenterService = supportCenterService;
        this.leaderboardRewardService = leaderboardRewardService;
        this.missionRewardService = missionRewardService;
        this.cashbackRewardService = cashbackRewardService;
        this.depositOrderLifecycleService = depositOrderLifecycleService;
        this.clientDepositService = clientDepositService;
    }

    @GetMapping("/me/center")
    public String myCenter(HttpSession session, Model model) {
        return render(session, model, "account");
    }

    @GetMapping("/me/favorites")
    public String favorites(HttpSession session, Model model) {
        return render(session, model, "favorites");
    }

    @GetMapping("/me/password")
    public String password(HttpSession session, Model model) {
        return render(session, model, "password");
    }

    @PostMapping("/me/password/send-otp")
    public String sendPasswordOtp(HttpSession session,
                                  RedirectAttributes ra,
                                  @RequestParam(name = "channel", required = false) String channel) {
        Long uid = AuthSession.getUserId(session);

        if (uid == null) {
            return "redirect:/auth/login";
        }

        try {
            OtpService.OtpSendResult result = otpService.sendOtp(
                    uid,
                    channel,
                    OtpService.PURPOSE_PASSWORD
            );

            ra.addFlashAttribute("passwordSuccess", result.message());
        } catch (Exception ex) {
            ra.addFlashAttribute("passwordError", ex.getMessage());
        }

        return "redirect:/me/password";
    }

    @PostMapping("/me/password/change")
    public String changePassword(HttpSession session,
                                 HttpServletRequest request,
                                 RedirectAttributes ra,
                                 @RequestParam(required = false) String currentPassword,
                                 @RequestParam(required = false) String newPassword,
                                 @RequestParam(required = false) String confirmPassword,
                                 @RequestParam(required = false) String otpCode,
                                 @RequestParam(name = "channel", required = false) String channel) {
        Long uid = AuthSession.getUserId(session);

        if (uid == null) {
            return "redirect:/auth/login";
        }

        try {
            accountSecurityService.changePasswordWithOtp(
                    uid,
                    currentPassword,
                    newPassword,
                    confirmPassword,
                    otpCode,
                    channel,
                    request
            );

            ra.addFlashAttribute("passwordSuccess", "Đổi mật khẩu thành công.");
        } catch (Exception ex) {
            ra.addFlashAttribute("passwordError", ex.getMessage());
        }

        return "redirect:/me/password";
    }

    @GetMapping("/me/devices")
    public String devices(HttpSession session,
                          HttpServletRequest request,
                          Model model) {
        model.addAttribute("device_request", request);
        return render(session, model, "devices");
    }

    @PostMapping("/me/devices/logout-selected")
    public String logoutSelectedDevices(HttpSession session,
                                        HttpServletRequest request,
                                        RedirectAttributes ra,
                                        @RequestParam(name = "deviceIds", required = false) List<UUID> deviceIds,
                                        @RequestParam(name = "securityPassword", required = false) String securityPassword) {
        Long uid = AuthSession.getUserId(session);

        if (uid == null) {
            return "redirect:/auth/login";
        }

        try {
            UserDeviceService.LogoutDeviceResult result =
                    userDeviceService.logoutSelectedDevices(uid, deviceIds, request, securityPassword);

            int invalidatedSessions = activeSessionRegistry.invalidateDevices(deviceIds, session.getId());

            if (result.currentDeviceAffected()) {
                AuthSession.clear(session);
                session.invalidate();

                ra.addFlashAttribute(
                        "logoutMessage",
                        "Đã xác minh bảo mật và đăng xuất thiết bị hiện tại. Vui lòng đăng nhập lại."
                );

                return "redirect:/auth/login";
            }

            ra.addFlashAttribute(
                    "deviceSuccess",
                    "Đã xác minh bảo mật và đăng xuất thiết bị đã chọn. Token vô hiệu hóa: "
                            + result.revokedTokenCount()
                            + ", session bị đá: "
                            + invalidatedSessions
            );
        } catch (Exception ex) {
            ra.addFlashAttribute("deviceError", ex.getMessage());
        }

        return "redirect:/me/devices";
    }

    @PostMapping("/me/devices/logout-all")
    public String logoutAllDevices(HttpSession session,
                                   RedirectAttributes ra,
                                   @RequestParam(name = "securityPassword", required = false) String securityPassword) {
        Long uid = AuthSession.getUserId(session);

        if (uid == null) {
            return "redirect:/auth/login";
        }

        try {
            List<UUID> allDeviceIds = userDeviceService.findAllDeviceIds(uid);

            UserDeviceService.LogoutDeviceResult result =
                    userDeviceService.logoutAllDevices(uid, securityPassword);

            int invalidatedSessions = activeSessionRegistry.invalidateAllByUserDevices(
                    allDeviceIds,
                    session.getId()
            );

            AuthSession.clear(session);
            session.invalidate();

            ra.addFlashAttribute(
                    "logoutMessage",
                    "Đã xác minh bảo mật và đăng xuất khỏi tất cả thiết bị. Token vô hiệu hóa: "
                            + result.revokedTokenCount()
                            + ", session bị đá: "
                            + invalidatedSessions
            );

            return "redirect:/auth/login";
        } catch (Exception ex) {
            ra.addFlashAttribute("deviceError", ex.getMessage());
            return "redirect:/me/devices";
        }
    }

    @GetMapping("/me/security")
    public String security(HttpSession session,
                           Model model,
                           @RequestParam(name = "type", required = false, defaultValue = "ALL") String type,
                           @RequestParam(name = "q", required = false) String q,
                           @RequestParam(name = "page", required = false, defaultValue = "1") Integer page,
                           @RequestParam(name = "size", required = false, defaultValue = "20") Integer size) {
        model.addAttribute("sec_type", type);
        model.addAttribute("sec_q", q);
        model.addAttribute("sec_page", page == null ? 1 : page);
        model.addAttribute("sec_size", size == null ? 20 : size);

        return render(session, model, "security");
    }

    @GetMapping("/me/deposit")
    public String deposit(HttpSession session, Model model, RedirectAttributes ra) {
        Long uid = AuthSession.getUserId(session);
        if (uid == null) {
            return "redirect:/auth/login";
        }
        if (!withdrawClientService.isBankLinked(uid)) {
            ra.addFlashAttribute("bankNotice", "Bạn cần liên kết tài khoản ngân hàng trước khi nạp tiền.");
            return "redirect:/me/bank";
        }
        return render(session, model, "deposit");
    }

    @GetMapping("/me/withdraw")
    public String withdraw(HttpSession session, Model model, RedirectAttributes ra) {
        Long uid = AuthSession.getUserId(session);
        if (uid == null) {
            return "redirect:/auth/login";
        }
        if (!withdrawClientService.isBankLinked(uid)) {
            ra.addFlashAttribute("bankNotice", "Bạn cần liên kết tài khoản ngân hàng trước khi rút tiền.");
            return "redirect:/me/bank";
        }
        return render(session, model, "withdraw");
    }

    @GetMapping("/me/bank")
    public String bank(HttpSession session, Model model) {
        return render(session, model, "bank");
    }

    @PostMapping("/me/withdraw/send-otp")
    public String sendWithdrawOtp(HttpSession session,
                                  RedirectAttributes ra,
                                  @RequestParam(required = false) Long amountChip,
                                  @RequestParam(name = "channel", required = false) String channel) {
        Long uid = AuthSession.getUserId(session);

        if (uid == null) {
            return "redirect:/auth/login";
        }

        if (!withdrawClientService.isBankLinked(uid)) {
            ra.addFlashAttribute("bankNotice", "Bạn cần liên kết tài khoản ngân hàng trước khi rút tiền.");
            return "redirect:/me/bank";
        }

        try {
            withdrawClientService.validateWithdrawPreconditions(uid, amountChip);

            if (!otpService.isLargeWithdraw(amountChip)) {
                ra.addFlashAttribute(
                        "withdrawSuccess",
                        "Số tiền rút dưới " + OtpService.LARGE_WITHDRAW_THRESHOLD_CHIP + " CHIP nên không bắt buộc OTP."
                );
                return "redirect:/me/withdraw";
            }

            OtpService.OtpSendResult result = otpService.sendOtp(
                    uid,
                    channel,
                    OtpService.PURPOSE_WITHDRAW
            );

            ra.addFlashAttribute("withdrawSuccess", result.message());
        } catch (Exception ex) {
            ra.addFlashAttribute("withdrawError", ex.getMessage());
        }

        return "redirect:/me/withdraw";
    }

    @PostMapping("/me/withdraw/bank")
    public String saveBank(HttpSession session,
                           RedirectAttributes ra,
                           @RequestParam(required = false) String bankAccountName,
                           @RequestParam(required = false) String bankCode,
                           @RequestParam(required = false) String bankName,
                           @RequestParam(required = false) String bankAccountNo) {
        Long uid = AuthSession.getUserId(session);

        if (uid == null) {
            return "redirect:/auth/login";
        }

        try {
            withdrawClientService.upsertBankInfo(uid, bankAccountName, bankCode, bankName, bankAccountNo);
            ra.addFlashAttribute("withdrawSuccess", "Đã lưu thông tin ngân hàng thành công.");
        } catch (Exception ex) {
            ra.addFlashAttribute("withdrawError", ex.getMessage());
        }

        return "redirect:/me/withdraw";
    }

    @PostMapping("/me/bank/save")
    public String saveBankFromBankSection(HttpSession session,
                                          RedirectAttributes ra,
                                          @RequestParam(required = false) String bankAccountName,
                                          @RequestParam(required = false) String bankCode,
                                          @RequestParam(required = false) String bankName,
                                          @RequestParam(required = false) String bankAccountNo) {
        Long uid = AuthSession.getUserId(session);

        if (uid == null) {
            return "redirect:/auth/login";
        }

        try {
            withdrawClientService.upsertBankInfo(uid, bankAccountName, bankCode, bankName, bankAccountNo);
            ra.addFlashAttribute("bankSuccess", "Đã lưu thông tin ngân hàng thành công.");
        } catch (Exception ex) {
            ra.addFlashAttribute("bankError", ex.getMessage());
        }

        return "redirect:/me/bank";
    }

    @PostMapping("/me/withdraw/password")
    public String saveWithdrawPassword(HttpSession session,
                                       RedirectAttributes ra,
                                       @RequestParam(required = false) String currentPassword,
                                       @RequestParam(required = false) String newPassword,
                                       @RequestParam(required = false) String confirmPassword) {
        Long uid = AuthSession.getUserId(session);

        if (uid == null) {
            return "redirect:/auth/login";
        }

        try {
            withdrawClientService.upsertWithdrawPassword(uid, currentPassword, newPassword, confirmPassword);
            ra.addFlashAttribute("withdrawSuccess", "Đã cài mật khẩu rút thành công.");
        } catch (Exception ex) {
            ra.addFlashAttribute("withdrawError", ex.getMessage());
        }

        return "redirect:/me/withdraw";
    }

    @PostMapping("/me/withdraw/create")
    public String createWithdraw(HttpSession session,
                                 RedirectAttributes ra,
                                 @RequestParam(required = false) Long amountChip,
                                 @RequestParam(required = false) String withdrawPassword,
                                 @RequestParam(required = false) String otpCode,
                                 @RequestParam(name = "channel", required = false) String channel,
                                 @RequestParam(required = false) String note) {
        Long uid = AuthSession.getUserId(session);

        if (uid == null) {
            return "redirect:/auth/login";
        }

        if (!withdrawClientService.isBankLinked(uid)) {
            ra.addFlashAttribute("bankNotice", "Bạn cần liên kết tài khoản ngân hàng trước khi rút tiền.");
            return "redirect:/me/bank";
        }

        try {
            withdrawClientService.validateWithdrawPreconditions(uid, amountChip);

            if (otpService.isLargeWithdraw(amountChip)) {
                otpService.verifyAndConsume(uid, channel, OtpService.PURPOSE_WITHDRAW, otpCode);
            }

            Long requestId = withdrawClientService.createWithdrawRequest(uid, amountChip, withdrawPassword, note);
            ra.addFlashAttribute("withdrawSuccess", "Đã tạo lệnh rút #" + requestId + " thành công.");
        } catch (Exception ex) {
            ra.addFlashAttribute("withdrawError", ex.getMessage());
        }

        return "redirect:/me/withdraw";
    }

    @GetMapping("/me/bets")
    public String bets(HttpSession session,
                       Model model,
                       @RequestParam(name = "cat", required = false) String cat,
                       @RequestParam(name = "range", required = false, defaultValue = "all") String range,
                       @RequestParam(name = "from", required = false) String from,
                       @RequestParam(name = "to", required = false) String to,
                       @RequestParam(name = "provider", required = false) Long providerId,
                       @RequestParam(name = "q", required = false) String q,
                       @RequestParam(name = "page", required = false, defaultValue = "1") Integer page,
                       @RequestParam(name = "size", required = false, defaultValue = "20") Integer size) {
        model.addAttribute("bh_cat", cat);
        model.addAttribute("bh_range", range);
        model.addAttribute("bh_from", from);
        model.addAttribute("bh_to", to);
        model.addAttribute("bh_provider", providerId);
        model.addAttribute("bh_q", q);
        model.addAttribute("bh_page", page == null ? 1 : page);
        model.addAttribute("bh_size", size == null ? 20 : size);

        return render(session, model, "bets");
    }

    @GetMapping("/me/vip")
    public String vip(HttpSession session, Model model) {
        return render(session, model, "vip");
    }

    @GetMapping("/me/transactions")
    public String transactions(HttpSession session,
                               Model model,
                               @RequestParam(name = "tab", required = false, defaultValue = "all") String tab,
                               @RequestParam(name = "range", required = false, defaultValue = "all") String range,
                               @RequestParam(name = "from", required = false) String from,
                               @RequestParam(name = "to", required = false) String to,
                               @RequestParam(name = "status", required = false, defaultValue = "ALL") String status,
                               @RequestParam(name = "q", required = false) String q,
                               @RequestParam(name = "page", required = false, defaultValue = "1") Integer page,
                               @RequestParam(name = "size", required = false, defaultValue = "20") Integer size) {
        model.addAttribute("tx_tab", tab);
        model.addAttribute("tx_range", range);
        model.addAttribute("tx_from", from);
        model.addAttribute("tx_to", to);
        model.addAttribute("tx_status", status);
        model.addAttribute("tx_q", q);
        model.addAttribute("tx_page", page == null ? 1 : page);
        model.addAttribute("tx_size", size == null ? 20 : size);

        return render(session, model, "transactions");
    }

    @GetMapping("/me/profitloss")
    public String profitloss(HttpSession session) {
        // Mục này đã bỏ khỏi Me Center; giữ redirect để bookmark cũ không lỗi.
        return "redirect:/me/center";
    }

    @GetMapping("/me/rewards")
    public String rewards(HttpSession session, Model model) {
        return render(session, model, "rewards");
    }

    @PostMapping("/me/rewards/leaderboard/claim")
    public String claimLeaderboardReward(HttpSession session,
                                         @RequestParam("progressId") Long progressId,
                                         RedirectAttributes redirectAttributes) {
        Long uid = AuthSession.getUserId(session);

        if (uid == null) {
            return "redirect:/auth/login";
        }

        try {
            String message = leaderboardRewardService.claimLeaderboardReward(uid, progressId == null ? 0L : progressId);
            redirectAttributes.addFlashAttribute("rewardMessage", message);
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute(
                    "rewardError",
                    ex.getMessage() == null ? "Không nhận được thưởng BXH." : ex.getMessage()
            );
        }

        return "redirect:/me/rewards";
    }

    @PostMapping("/me/rewards/missions/claim")
    public String claimMissionReward(HttpSession session,
                                     @RequestParam("progressId") Long progressId,
                                     RedirectAttributes redirectAttributes) {
        Long uid = AuthSession.getUserId(session);

        if (uid == null) {
            return "redirect:/auth/login";
        }

        try {
            MissionRewardService.MissionClaimResult result =
                    missionRewardService.claim(uid, progressId == null ? 0L : progressId);
            redirectAttributes.addFlashAttribute("rewardMessage", result.message());
            redirectAttributes.addFlashAttribute("rewardAmount", result.rewardAmount());
            redirectAttributes.addFlashAttribute("rewardType", result.rewardType());
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute(
                    "rewardError",
                    ex.getMessage() == null ? "Không nhận được thưởng nhiệm vụ." : ex.getMessage()
            );
        }

        return "redirect:/me/rewards?tab=missions";
    }

    @PostMapping("/me/rewards/cashback/claim")
    public String claimCashbackReward(HttpSession session,
                                      @RequestParam("gameId") Long gameId,
                                      RedirectAttributes redirectAttributes) {
        Long uid = AuthSession.getUserId(session);

        if (uid == null) {
            return "redirect:/auth/login";
        }

        try {
            String message = cashbackRewardService.claim(uid, gameId == null ? 0L : gameId);
            redirectAttributes.addFlashAttribute("rewardMessage", message);
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute(
                    "rewardError",
                    ex.getMessage() == null ? "Không nhận được tiền hoàn." : ex.getMessage()
            );
        }

        return "redirect:/me/rewards?tab=cashback";
    }

    @GetMapping("/me/referral")
    public String referral(HttpSession session) {
        // Mục này đã bỏ khỏi Me Center; giữ redirect để bookmark cũ không lỗi.
        return "redirect:/me/center";
    }

    @GetMapping("/me/mailbox")
    public String mailbox(HttpSession session, Model model) {
        return render(session, model, "mailbox");
    }
    
    @GetMapping("/me/mailbox/tickets/{ticketId}")
    public String mailboxTicketDetail(HttpSession session,
                                      Model model,
                                      RedirectAttributes ra,
                                      @PathVariable Long ticketId) {
        Long uid = AuthSession.getUserId(session);

        if (uid == null) {
            return "redirect:/auth/login";
        }

        try {
            model.addAttribute("support_ticket_id", ticketId);
            return render(session, model, "support-ticket-detail");
        } catch (Exception ex) {
            ra.addFlashAttribute("supportError", ex.getMessage());
            return "redirect:/me/mailbox";
        }
    }

    @PostMapping("/me/mailbox/{notificationId}/read")
    public String markNotificationRead(HttpSession session,
                                       @PathVariable Long notificationId) {
        Long uid = AuthSession.getUserId(session);

        if (uid == null) {
            return "redirect:/auth/login";
        }

        supportCenterService.markNotificationRead(uid, notificationId);
        return "redirect:/me/mailbox";
    }

    @PostMapping("/me/mailbox/read-all")
    public String markAllNotificationsRead(HttpSession session) {
        Long uid = AuthSession.getUserId(session);

        if (uid == null) {
            return "redirect:/auth/login";
        }

        supportCenterService.markAllNotificationsRead(uid);
        return "redirect:/me/mailbox";
    }

    @GetMapping("/me/support/faqs")
    public String supportFaqs(HttpSession session,
                              Model model,
                              @RequestParam(name = "category", required = false) String category) {
        model.addAttribute("support_faq_category", category);
        return render(session, model, "support-faqs");
    }

    @GetMapping("/me/support/tickets")
    public String supportTickets(HttpSession session, Model model) {
        return render(session, model, "support-tickets");
    }

    @PostMapping("/me/support/tickets/create")
    public String createSupportTicket(HttpSession session,
                                      RedirectAttributes ra,
                                      @RequestParam(required = false) String category,
                                      @RequestParam(required = false) String subject,
                                      @RequestParam(required = false) String message,
                                      @RequestParam(required = false) MultipartFile file) {
        Long uid = AuthSession.getUserId(session);

        if (uid == null) {
            return "redirect:/auth/login";
        }

        try {
            Long ticketId = supportCenterService.createTicket(uid, category, subject, message, file);
            ra.addFlashAttribute("supportSuccess", "Đã gửi yêu cầu hỗ trợ #" + ticketId + ".");
            return "redirect:/me/support/tickets/" + ticketId;
        } catch (Exception ex) {
            ra.addFlashAttribute("supportError", ex.getMessage());
            return "redirect:/me/support/tickets";
        }
    }

    @GetMapping("/me/support/tickets/{ticketId}")
    public String supportTicketDetail(HttpSession session,
                                      Model model,
                                      RedirectAttributes ra,
                                      @PathVariable Long ticketId) {
        Long uid = AuthSession.getUserId(session);

        if (uid == null) {
            return "redirect:/auth/login";
        }

        try {
            model.addAttribute("support_ticket_id", ticketId);
            return render(session, model, "support-ticket-detail");
        } catch (Exception ex) {
            ra.addFlashAttribute("supportError", ex.getMessage());
            return "redirect:/me/support/tickets";
        }
    }

    @PostMapping("/me/support/tickets/{ticketId}/message")
    public String addSupportTicketMessage(HttpSession session,
                                          RedirectAttributes ra,
                                          @PathVariable Long ticketId,
                                          @RequestParam(required = false) String message,
                                          @RequestParam(required = false) MultipartFile file) {
        Long uid = AuthSession.getUserId(session);

        if (uid == null) {
            return "redirect:/auth/login";
        }

        try {
            supportCenterService.addUserMessage(uid, ticketId, message, file);
            ra.addFlashAttribute("supportSuccess", "Đã gửi phản hồi.");
        } catch (Exception ex) {
            ra.addFlashAttribute("supportError", ex.getMessage());
        }

        return "redirect:/me/support/tickets/" + ticketId;
    }
    
    
    @PostMapping("/me/mailbox/tickets/{ticketId}/message")
    public String addMailboxTicketMessage(HttpSession session,
                                          RedirectAttributes ra,
                                          @PathVariable Long ticketId,
                                          @RequestParam(required = false) String message,
                                          @RequestParam(required = false) MultipartFile file) {
        Long uid = AuthSession.getUserId(session);

        if (uid == null) {
            return "redirect:/auth/login";
        }

        try {
            supportCenterService.addUserMessage(uid, ticketId, message, file);
            ra.addFlashAttribute("supportSuccess", "Đã gửi phản hồi.");
        } catch (Exception ex) {
            ra.addFlashAttribute("supportError", ex.getMessage());
        }

        return "redirect:/me/mailbox/tickets/" + ticketId;
    }
    
    
    @PostMapping("/me/mailbox/tickets/{ticketId}/delete")
    public String deleteMailboxTicket(HttpSession session,
                                      RedirectAttributes ra,
                                      @PathVariable Long ticketId) {
        Long uid = AuthSession.getUserId(session);

        if (uid == null) {
            return "redirect:/auth/login";
        }

        try {
            supportCenterService.deleteTicketConversation(uid, ticketId);
            ra.addFlashAttribute("supportSuccess", "Đã dừng và xóa cuộc trò chuyện.");
        } catch (Exception ex) {
            ra.addFlashAttribute("supportError", ex.getMessage());
        }

        return "redirect:/me/mailbox";
    }
    

    @GetMapping("/me/cashback")
    public String cashback(HttpSession session) {
        // Giữ tương thích bookmark cũ và mở đúng tab Hoàn tiền trong Nhận thưởng.
        return "redirect:/me/rewards?tab=cashback";
    }

    private String render(HttpSession session, Model model, String section) {
        Long uid = AuthSession.getUserId(session);

        if (uid == null) {
            return "redirect:/auth/login";
        }

        // Đóng các đơn nạp VNPAY đã chờ quá 15 phút trước khi tính badge/tổng quan My Center.
        depositOrderLifecycleService.expireStalePendingOrdersForUser(uid);

        model.addAttribute("pageTitle", "Trung Tâm Của Tôi");
        model.addAttribute("contentTemplate", "client/pages/me-center");
        model.addAttribute("contentFragment", "content");
        model.addAttribute("mcSection", section);
        model.addAttribute("mc", myCenterService.build(uid));
        model.addAttribute("largeWithdrawThreshold", OtpService.LARGE_WITHDRAW_THRESHOLD_CHIP);

        if ("bets".equals(section)) {
            betHistoryService.enrichModel(uid, model);
        }

        if ("vip".equals(section)) {
            model.addAttribute("vip", vipCenterService.build(uid));
        }

        if ("rewards".equals(section)) {
            model.addAttribute("promoCards", promotionPageService.getActivePromotionCards());
        }

        if ("rewards".equals(section)) {
            model.addAttribute("promoClaimProgress", promotionPageService.getClaimProgress(uid));
            model.addAttribute("missionCenter", missionRewardService.getMissionCenter(uid));
            model.addAttribute("leaderboardRewards", leaderboardRewardService.findUserLeaderboardRewards(uid));
            model.addAttribute("cashbackCenter", cashbackRewardService.build(uid));
        }

        if ("deposit".equals(section)) {
            model.addAttribute("depositPackages", promotionPageService.getActiveDepositPackages());
            model.addAttribute("promoCards", promotionPageService.getDepositPromotionCards(uid));
            model.addAttribute("pendingDepositOrders", clientDepositService.findActivePendingOrders(uid));
            model.addAttribute("maxPendingDepositOrders", ClientDepositService.MAX_ACTIVE_PENDING_ORDERS);
        }

        if ("account".equals(section) || "deposit".equals(section) || "withdraw".equals(section) || "bank".equals(section)) {
            model.addAttribute("withdrawVm", withdrawClientService.build(uid));
        }

        if ("favorites".equals(section)) {
            model.addAttribute("favorites", userFavoriteGameService.build(uid));
        }

        if ("transactions".equals(section)) {
            String tab = (String) model.getAttribute("tx_tab");
            String range = (String) model.getAttribute("tx_range");
            String from = (String) model.getAttribute("tx_from");
            String to = (String) model.getAttribute("tx_to");
            String status = (String) model.getAttribute("tx_status");
            String q = (String) model.getAttribute("tx_q");
            Integer page = (Integer) model.getAttribute("tx_page");
            Integer size = (Integer) model.getAttribute("tx_size");

            model.addAttribute("tx", transactionHistoryService.build(uid, tab, range, from, to, status, q, page, size));
        }

        if ("security".equals(section)) {
            String type = (String) model.getAttribute("sec_type");
            String q = (String) model.getAttribute("sec_q");
            Integer page = (Integer) model.getAttribute("sec_page");
            Integer size = (Integer) model.getAttribute("sec_size");

            model.addAttribute("security", securityHistoryService.build(uid, type, q, page, size));
        }

        if ("devices".equals(section)) {
            HttpServletRequest request = (HttpServletRequest) model.getAttribute("device_request");
            model.addAttribute("devices", userDeviceService.build(uid, request));
        }

        if ("mailbox".equals(section)) {
            model.addAttribute("supportTickets", supportCenterService.buildTickets(uid));
        }

        if ("support-faqs".equals(section)) {
            String category = (String) model.getAttribute("support_faq_category");
            model.addAttribute("supportFaqs", supportCenterService.buildFaqPage(category));
        }

        if ("support-tickets".equals(section)) {
            model.addAttribute("supportTickets", supportCenterService.buildTickets(uid));
        }

        if ("support-ticket-detail".equals(section)) {
            Object ticketIdObj = model.getAttribute("support_ticket_id");

            if (ticketIdObj instanceof Long ticketId) {
                model.addAttribute("supportTicketDetail", supportCenterService.buildTicketDetail(uid, ticketId));
            }
        }

        return "client/layout";
    }
}