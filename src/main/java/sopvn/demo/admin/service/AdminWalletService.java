package sopvn.demo.admin.service;

import lombok.RequiredArgsConstructor;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sopvn.demo.admin.dto.BalanceAdjustmentRequest;
import sopvn.demo.admin.dto.WalletHoldDto;
import sopvn.demo.admin.dto.WalletLedgerDto;
import sopvn.demo.admin.dto.WalletSummaryDto;
import sopvn.demo.admin.entity.AdminActionEntity;
import sopvn.demo.admin.repository.AdminActionRepository;
import sopvn.demo.core.entity.UserEntity;
import sopvn.demo.core.repository.UserRepository;
import sopvn.demo.wallet.entity.WalletEntity;
import sopvn.demo.wallet.entity.WalletHoldEntity;
import sopvn.demo.wallet.entity.WalletLedgerEntryEntity;
import sopvn.demo.wallet.repository.WalletHoldRepository;
import sopvn.demo.wallet.repository.WalletLedgerEntryRepository;
import sopvn.demo.wallet.repository.WalletRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AdminWalletService {

	@Autowired
    private  WalletRepository walletRepository;
	@Autowired
    private  WalletLedgerEntryRepository ledgerRepository;
	@Autowired
    private  AdminActionRepository adminActionRepository;
	@Autowired
    private  UserRepository userRepository; // Để lấy info admin thực hiện
	@Autowired
    private WalletHoldRepository walletHoldRepository;

    // 1. Lấy danh sách ví (có phân trang & tìm kiếm)
    public Page<WalletSummaryDto> getWallets(String keyword, Pageable pageable) {
        Page<WalletEntity> wallets = walletRepository.searchWallets(keyword, pageable);
        return wallets.map(this::mapToDto);
    }

    // 2. Lấy chi tiết 1 ví
    public WalletSummaryDto getWalletDetail(Long walletId) {
        WalletEntity wallet = walletRepository.findById(walletId)
                .orElseThrow(() -> new RuntimeException("Wallet not found"));
        return mapToDto(wallet);
    }

    // 3. Điều chỉnh số dư (CỰC KỲ QUAN TRỌNG) [cite: 80, 483]
    @Transactional(rollbackFor = Exception.class) // Đảm bảo tính nhất quán (ACID)
    public void adjustBalance(Long walletId, BalanceAdjustmentRequest request, Long adminId) {
        WalletEntity wallet = walletRepository.findById(walletId)
                .orElseThrow(() -> new RuntimeException("Wallet not found"));

        // Lấy thông tin Admin đang thao tác
        UserEntity adminUser = userRepository.findById(adminId)
                .orElseThrow(() -> new RuntimeException("Admin user not found"));

        long amount = request.getAmount();
        String direction = request.getType().toUpperCase(); // CREDIT / DEBIT

        // Logic cộng/trừ
        if ("CREDIT".equals(direction)) {
            wallet.setAvailableBalance(wallet.getAvailableBalance() + amount);
        } else if ("DEBIT".equals(direction)) {
            if (wallet.getAvailableBalance() < amount) {
                throw new RuntimeException("Insufficient funds: Cannot debit more than available balance");
            }
            wallet.setAvailableBalance(wallet.getAvailableBalance() - amount);
        } else {
            throw new RuntimeException("Invalid adjustment type");
        }
        
        // Update ví
        walletRepository.save(wallet);

        // A. GHI SỔ CÁI (Ledger) - Bắt buộc 
        WalletLedgerEntryEntity ledger = new WalletLedgerEntryEntity();
        ledger.setWallet(wallet);
        ledger.setType("ADMIN_ADJUSTMENT"); // Loại giao dịch đặc biệt
        ledger.setDirection(direction);
        ledger.setAmount(amount);
        ledger.setRefType("ADMIN_ACTION");
        // Sinh UUID cho action để làm ref_id và idempotency key
        String actionRef = UUID.randomUUID().toString();
        ledger.setRefId(0L); // Có thể map sang ID của bảng AdminAction nếu muốn chặt chẽ hơn
        ledger.setIdempotencyKey(actionRef); 
        ledger.setCreatedAt(LocalDateTime.now());
        
        ledgerRepository.save(ledger);

        // B. GHI LOG ADMIN (Audit Log) - Bắt buộc 
        AdminActionEntity actionLog = new AdminActionEntity();
        actionLog.setAdminUser(adminUser);
        actionLog.setActionType("ADJUST_BALANCE");
        actionLog.setTargetType("WALLET");
        actionLog.setTargetId(walletId);
        actionLog.setReason(request.getReason() + " | Amount: " + amount + " " + direction);
        actionLog.setCreatedAt(LocalDateTime.now());
        
        adminActionRepository.save(actionLog);
    }

    
    
 // --- CHỨC NĂNG 4: Lấy lịch sử giao dịch (Ledger) ---
    public Page<WalletLedgerDto> getWalletLedger(Long walletId, Pageable pageable) {
        // Kiểm tra ví có tồn tại không
        if (!walletRepository.existsById(walletId)) {
            throw new RuntimeException("Wallet not found");
        }
        
        Page<WalletLedgerEntryEntity> entries = ledgerRepository.findByWalletIdOrderByCreatedAtDesc(walletId, pageable);
        
        // Convert Entity -> DTO
        return entries.map(this::mapToLedgerDto);
    }

    // --- CHỨC NĂNG 5: Lấy danh sách tiền bị giữ (Holds) ---
    public List<WalletHoldDto> getWalletHolds(Long walletId) {
        if (!walletRepository.existsById(walletId)) {
            throw new RuntimeException("Wallet not found");
        }

        List<WalletHoldEntity> holds = walletHoldRepository.findByWalletIdOrderByCreatedAtDesc(walletId);
        
        // Convert Entity -> DTO (Dùng Stream cho gọn)
        return holds.stream().map(this::mapToHoldDto).collect(Collectors.toList());
    }

    // --- Helper Mappers (Viết thủ công vì không dùng MapStruct) ---

    private WalletLedgerDto mapToLedgerDto(WalletLedgerEntryEntity entity) {
        WalletLedgerDto dto = new WalletLedgerDto();
        dto.setId(entity.getId());
        dto.setType(entity.getType());
        dto.setDirection(entity.getDirection());
        dto.setAmount(entity.getAmount());
        dto.setRefType(entity.getRefType());
        dto.setRefId(entity.getRefId());
        dto.setCreatedAt(entity.getCreatedAt());
        return dto;
    }

    private WalletHoldDto mapToHoldDto(WalletHoldEntity entity) {
        WalletHoldDto dto = new WalletHoldDto();
        dto.setId(entity.getId());
        dto.setHoldType(entity.getHoldType());
        dto.setAmount(entity.getAmount());
        dto.setStatus(entity.getStatus());
        dto.setRefId(entity.getRefId());
        dto.setCreatedAt(entity.getCreatedAt());
        dto.setReleasedAt(entity.getReleasedAt());
        return dto;
    }
    
 // Helper mapper
    private WalletSummaryDto mapToDto(WalletEntity w) {
        WalletSummaryDto dto = new WalletSummaryDto();
        dto.setWalletId(w.getId());
        dto.setUserId(w.getUser().getId());
        dto.setUsername(w.getUser().getUsername());
        dto.setEmail(w.getUser().getEmail());
        dto.setAvailableBalance(w.getAvailableBalance());
        dto.setHeldBalance(w.getHeldBalance());
        dto.setLifetimeEarned(w.getLifetimeEarned());
        dto.setStatus("ACTIVE"); // Giả định, hoặc lấy từ user status
        dto.setLastUpdated(w.getUpdatedAt());
        return dto;
    }
}