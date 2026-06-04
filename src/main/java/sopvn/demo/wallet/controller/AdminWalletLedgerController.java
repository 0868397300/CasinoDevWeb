package sopvn.demo.wallet.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import sopvn.demo.wallet.dto.WalletLedgerDto;
import sopvn.demo.wallet.entity.WalletLedgerEntryEntity;
import sopvn.demo.wallet.repository.WalletLedgerEntryRepository;
import sopvn.demo.wallet.service.AdminWalletService;

import java.time.LocalDateTime;

@Controller
@RequestMapping("/admin/wallets/ledger")
public class AdminWalletLedgerController {

    private static final org.slf4j.Logger logger = org.slf4j.LoggerFactory.getLogger(AdminWalletLedgerController.class);

    @Autowired
    private WalletLedgerEntryRepository walletLedgerEntryRepository;

    @Autowired
    private AdminWalletService adminWalletService;

    @Transactional(isolation = Isolation.READ_UNCOMMITTED, readOnly = true)
    @GetMapping
    public String viewLedger(Model model,
                             @RequestParam(required = false) String keyword,
                             @RequestParam(required = false) String type,
                             @RequestParam(required = false) String direction,
                             @RequestParam(required = false) String startDate,
                             @RequestParam(required = false) String endDate,
                             @RequestParam(defaultValue = "0") int page,
                             @RequestParam(defaultValue = "20") int size) {

        LocalDateTime start = LocalDateTime.of(2000, 1, 1, 0, 0);
        LocalDateTime end = LocalDateTime.of(2099, 12, 31, 23, 59);

        try {
            if (startDate != null && !startDate.isBlank()) {
                String sStr = startDate.trim();
                if (sStr.contains("T")) {
                    start = LocalDateTime.parse(sStr);
                } else {
                    start = java.time.LocalDate.parse(sStr).atStartOfDay();
                }
            }
        } catch (Exception ignored) {}

        try {
            if (endDate != null && !endDate.isBlank()) {
                String eStr = endDate.trim();
                if (eStr.contains("T")) {
                    end = LocalDateTime.parse(eStr);
                } else {
                    end = java.time.LocalDate.parse(eStr).atTime(23, 59, 59);
                }
            }
        } catch (Exception ignored) {}

        Page<WalletLedgerEntryEntity> pageData = walletLedgerEntryRepository.searchLedger(
                keyword != null ? keyword.trim() : null,
                type != null && !type.isBlank() ? type.trim() : null,
                direction != null && !direction.isBlank() ? direction.trim() : null,
                start,
                end,
                PageRequest.of(page, size, Sort.by("createdAt").descending())
        );

        // Map entities to DTOs in transactional context to avoid LazyInitializationException in Thymeleaf (OSIV is false)
        Page<WalletLedgerDto> dtoPage = pageData.map(entity -> {
            WalletLedgerDto dto = new WalletLedgerDto();
            dto.setId(entity.getId());
            dto.setType(entity.getType());
            dto.setDirection(entity.getDirection());
            dto.setAmount(entity.getAmount());
            dto.setRefType(entity.getRefType());
            dto.setRefId(entity.getRefId());
            dto.setCreatedAt(entity.getCreatedAt());
            dto.setIdempotencyKey(entity.getIdempotencyKey());
            if (entity.getWallet() != null && entity.getWallet().getUser() != null) {
                dto.setUserId(entity.getWallet().getUser().getId());
                dto.setUsername(entity.getWallet().getUser().getUsername());
                dto.setEmail(entity.getWallet().getUser().getEmail());
            }
            return dto;
        });

        model.addAttribute("systemLedgerPage", dtoPage);
        model.addAttribute("keyword", keyword);
        model.addAttribute("currentType", type);
        model.addAttribute("currentDirection", direction);
        model.addAttribute("startDate", startDate);
        model.addAttribute("endDate", endDate);
        
        model.addAttribute("activeModule", "WALLET");
        model.addAttribute("activeTab", "WALLET_LEDGER");

        logger.info("=== ANTIGRAVITY DEBUG START ===");
        logger.info("MODEL CLASS: {}", model.getClass().getName());
        logger.info("MODEL ATTRIBUTES: {}", model.asMap().keySet());
        logger.info("DEBUG LEDGER PAGE: {}", dtoPage);
        logger.info("DEBUG LEDGER PAGE CONTENT: {}", (dtoPage != null ? dtoPage.getContent() : "NULL"));
        logger.info("=== ANTIGRAVITY DEBUG END ===");

        return "admin/wallet/admin-wallet-ledger";
    }

    @GetMapping("/export")
    public void exportGeneralLedger(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String direction,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            jakarta.servlet.http.HttpServletResponse response) throws java.io.IOException {

        LocalDateTime start = LocalDateTime.of(2000, 1, 1, 0, 0);
        LocalDateTime end = LocalDateTime.of(2099, 12, 31, 23, 59);

        try {
            if (startDate != null && !startDate.isBlank()) {
                String sStr = startDate.trim();
                if (sStr.contains("T")) {
                    start = LocalDateTime.parse(sStr);
                } else {
                    start = java.time.LocalDate.parse(sStr).atStartOfDay();
                }
            }
        } catch (Exception ignored) {}

        try {
            if (endDate != null && !endDate.isBlank()) {
                String eStr = endDate.trim();
                if (eStr.contains("T")) {
                    end = LocalDateTime.parse(eStr);
                } else {
                    end = java.time.LocalDate.parse(eStr).atTime(23, 59, 59);
                }
            }
        } catch (Exception ignored) {}

        adminWalletService.exportGeneralLedgerToExcel(response, keyword, type, direction, start, end);
    }
}
