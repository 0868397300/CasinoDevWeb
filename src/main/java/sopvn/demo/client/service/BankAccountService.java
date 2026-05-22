package sopvn.demo.client.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.NoResultException;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sopvn.demo.client.viewmodel.BankAccountVm;
import sopvn.demo.client.viewmodel.BankOptionVm;
import sopvn.demo.core.entity.UserEntity;
import sopvn.demo.core.repository.UserRepository;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class BankAccountService {

    private final UserRepository userRepository;

    @PersistenceContext(unitName = "core")
    private EntityManager coreEm;

    public BankAccountService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public BankAccountVm build(long userId) {
        UserEntity user = getUser(userId);

        BankAccountVm vm = new BankAccountVm();
        vm.setBankCode(user.getBankCode());
        vm.setBankName(user.getBankName());
        vm.setBankAccountNo(user.getBankAccountNo());
        vm.setBankAccountName(user.getBankAccountName());
        vm.setBankLinkedAt(user.getBankLinkedAt());
        vm.setAccountNameLocked(user.getBankAccountNameLockedAt() != null);
        vm.setLinked(hasLinkedBank(user));
        vm.setBankOptions(getSupportedBanks());

        vm.setPendingDepositCount(countPendingDeposits(userId));
        vm.setPendingWithdrawCount(countPendingWithdraws(userId));
        vm.setLastDepositAt(findLastDepositAt(userId));
        vm.setLastWithdrawAt(findLastWithdrawAt(userId));

        return vm;
    }

    @Transactional
    public void saveBank(long userId,
                         String bankAccountName,
                         String bankCode,
                         String bankName,
                         String bankAccountNo) {
        UserEntity user = getUser(userId);

        String normalizedOwner = normalizeSpace(bankAccountName);
        String normalizedCode = normalizeCode(bankCode);
        String normalizedBankName = normalizeSpace(bankName);
        String normalizedAccountNo = normalizeAccountNo(bankAccountNo);

        if (normalizedCode == null) {
            throw new IllegalArgumentException("Bạn chưa chọn ngân hàng.");
        }

        Map<String, BankOptionVm> optionMap = getSupportedBanks()
                .stream()
                .collect(Collectors.toMap(BankOptionVm::getCode, Function.identity()));

        BankOptionVm selectedBank = optionMap.get(normalizedCode);

        if (selectedBank == null) {
            throw new IllegalArgumentException("Ngân hàng không hợp lệ hoặc chưa được hỗ trợ.");
        }

        if (normalizedBankName == null) {
            normalizedBankName = selectedBank.getName();
        }

        if (normalizedAccountNo == null) {
            throw new IllegalArgumentException("Bạn chưa nhập số tài khoản.");
        }

        if (!normalizedAccountNo.matches("\\d{6,30}")) {
            throw new IllegalArgumentException("Số tài khoản chỉ gồm 6 đến 30 chữ số.");
        }

        LocalDateTime now = LocalDateTime.now();

        boolean firstLink = user.getBankAccountNameLockedAt() == null
                || user.getBankAccountName() == null
                || user.getBankAccountName().isBlank();

        if (firstLink) {
            if (normalizedOwner == null) {
                throw new IllegalArgumentException("Lần đầu liên kết phải nhập tên chủ tài khoản.");
            }

            validateOwnerName(normalizedOwner);

            user.setBankAccountName(normalizedOwner.toUpperCase(Locale.ROOT));
            user.setBankAccountNameLockedAt(now);
        } else {
            String lockedOwner = user.getBankAccountName();

            if (normalizedOwner != null && !lockedOwner.equalsIgnoreCase(normalizedOwner)) {
                throw new IllegalArgumentException("Tên chủ tài khoản đã khóa từ lần đầu. Bạn chỉ được đổi ngân hàng và số tài khoản.");
            }
        }

        user.setBankCode(selectedBank.getCode());
        user.setBankName(normalizedBankName);
        user.setBankAccountNo(normalizedAccountNo);
        user.setBankLinkedAt(now);

        userRepository.save(user);
    }

    public List<BankOptionVm> getSupportedBanks() {
        return List.of(
                new BankOptionVm("VCB", "Ngân hàng TMCP Ngoại thương Việt Nam", "Vietcombank"),
                new BankOptionVm("TCB", "Ngân hàng TMCP Kỹ thương Việt Nam", "Techcombank"),
                new BankOptionVm("MB", "Ngân hàng TMCP Quân đội", "MB Bank"),
                new BankOptionVm("ACB", "Ngân hàng TMCP Á Châu", "ACB"),
                new BankOptionVm("BIDV", "Ngân hàng TMCP Đầu tư và Phát triển Việt Nam", "BIDV"),
                new BankOptionVm("CTG", "Ngân hàng TMCP Công thương Việt Nam", "VietinBank"),
                new BankOptionVm("VPB", "Ngân hàng TMCP Việt Nam Thịnh Vượng", "VPBank"),
                new BankOptionVm("TPB", "Ngân hàng TMCP Tiên Phong", "TPBank"),
                new BankOptionVm("STB", "Ngân hàng TMCP Sài Gòn Thương Tín", "Sacombank"),
                new BankOptionVm("HDB", "Ngân hàng TMCP Phát triển TP.HCM", "HDBank"),
                new BankOptionVm("VIB", "Ngân hàng TMCP Quốc tế Việt Nam", "VIB"),
                new BankOptionVm("MSB", "Ngân hàng TMCP Hàng Hải Việt Nam", "MSB"),
                new BankOptionVm("OCB", "Ngân hàng TMCP Phương Đông", "OCB"),
                new BankOptionVm("SHB", "Ngân hàng TMCP Sài Gòn - Hà Nội", "SHB"),
                new BankOptionVm("OTHER", "Ngân hàng khác", "Khác")
        );
    }

    private UserEntity getUser(long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new IllegalStateException("Không tìm thấy người dùng."));
    }

    private boolean hasLinkedBank(UserEntity user) {
        return user != null
                && notBlank(user.getBankAccountName())
                && notBlank(user.getBankName())
                && notBlank(user.getBankAccountNo());
    }

    private void validateOwnerName(String ownerName) {
        if (ownerName.length() < 3 || ownerName.length() > 120) {
            throw new IllegalArgumentException("Tên chủ tài khoản phải từ 3 đến 120 ký tự.");
        }

        if (!ownerName.matches("^[\\p{L} .'-]+$")) {
            throw new IllegalArgumentException("Tên chủ tài khoản chỉ nên chứa chữ cái và khoảng trắng.");
        }
    }

    private String normalizeCode(String value) {
        String normalized = normalizeSpace(value);
        return normalized == null ? null : normalized.toUpperCase(Locale.ROOT);
    }

    private String normalizeAccountNo(String value) {
        String normalized = normalizeSpace(value);

        if (normalized == null) {
            return null;
        }

        return normalized.replaceAll("[\\s.-]", "");
    }

    private String normalizeSpace(String value) {
        if (value == null) {
            return null;
        }

        String normalized = value.trim().replaceAll("\\s+", " ");

        return normalized.isBlank() ? null : normalized;
    }

    private boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }

    private long countPendingDeposits(long userId) {
        Object value = coreEm.createNativeQuery("""
                SELECT COUNT(1)
                FROM payment.deposit_orders
                WHERE user_id = ?
                  AND status IN (N'PENDING', N'PROCESSING')
                """)
                .setParameter(1, userId)
                .getSingleResult();

        return value == null ? 0L : ((Number) value).longValue();
    }

    private long countPendingWithdraws(long userId) {
        Object value = coreEm.createNativeQuery("""
                SELECT COUNT(1)
                FROM payment.withdraw_requests
                WHERE user_id = ?
                  AND status IN (N'PENDING_REVIEW', N'APPROVED')
                """)
                .setParameter(1, userId)
                .getSingleResult();

        return value == null ? 0L : ((Number) value).longValue();
    }

    private LocalDateTime findLastDepositAt(long userId) {
        return findOneDate("""
                SELECT TOP 1 COALESCE(completed_at, created_at)
                FROM payment.deposit_orders
                WHERE user_id = ?
                ORDER BY COALESCE(completed_at, created_at) DESC
                """, userId);
    }

    private LocalDateTime findLastWithdrawAt(long userId) {
        return findOneDate("""
                SELECT TOP 1 COALESCE(decided_at, created_at)
                FROM payment.withdraw_requests
                WHERE user_id = ?
                ORDER BY COALESCE(decided_at, created_at) DESC
                """, userId);
    }

    private LocalDateTime findOneDate(String sql, long userId) {
        try {
            Object value = coreEm.createNativeQuery(sql)
                    .setParameter(1, userId)
                    .getSingleResult();

            if (value == null) {
                return null;
            }

            if (value instanceof LocalDateTime localDateTime) {
                return localDateTime;
            }

            if (value instanceof Timestamp timestamp) {
                return timestamp.toLocalDateTime();
            }

            return null;
        } catch (NoResultException ex) {
            return null;
        }
    }
}