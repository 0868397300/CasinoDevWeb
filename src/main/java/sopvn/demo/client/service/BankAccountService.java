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
            throw new IllegalArgumentException("Please select a bank.");
        }

        Map<String, BankOptionVm> optionMap = getSupportedBanks()
                .stream()
                .collect(Collectors.toMap(BankOptionVm::getCode, Function.identity()));

        BankOptionVm selectedBank = optionMap.get(normalizedCode);

        if (selectedBank == null) {
            throw new IllegalArgumentException("The bank is invalid or not supported.");
        }

        if (normalizedBankName == null) {
            normalizedBankName = selectedBank.getName();
        }

        if (normalizedAccountNo == null) {
            throw new IllegalArgumentException("Please enter your bank account number.");
        }

        if (!normalizedAccountNo.matches("\\d{6,30}")) {
            throw new IllegalArgumentException("The bank account number must contain 6 to 30 digits.");
        }

        LocalDateTime now = LocalDateTime.now();

        boolean firstLink = user.getBankAccountNameLockedAt() == null
                || user.getBankAccountName() == null
                || user.getBankAccountName().isBlank();

        if (firstLink) {
            if (normalizedOwner == null) {
                throw new IllegalArgumentException("The account holder name is required when linking a bank account for the first time.");
            }

            validateOwnerName(normalizedOwner);

            user.setBankAccountName(normalizedOwner.toUpperCase(Locale.ROOT));
            user.setBankAccountNameLockedAt(now);
        } else {
            String lockedOwner = user.getBankAccountName();

            if (normalizedOwner != null && !lockedOwner.equalsIgnoreCase(normalizedOwner)) {
                throw new IllegalArgumentException("The account holder name was locked after the first link. You can only change the bank and account number.");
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
                new BankOptionVm("VCB", "Joint Stock Commercial Bank for Foreign Trade of Vietnam", "Vietcombank"),
                new BankOptionVm("TCB", "Vietnam Technological and Commercial Joint Stock Bank", "Techcombank"),
                new BankOptionVm("MB", "Military Commercial Joint Stock Bank", "MB Bank"),
                new BankOptionVm("ACB", "Asia Commercial Joint Stock Bank", "ACB"),
                new BankOptionVm("BIDV", "Joint Stock Commercial Bank for Investment and Development of Vietnam", "BIDV"),
                new BankOptionVm("CTG", "Vietnam Joint Stock Commercial Bank for Industry and Trade", "VietinBank"),
                new BankOptionVm("VPB", "Vietnam Prosperity Joint Stock Commercial Bank", "VPBank"),
                new BankOptionVm("TPB", "Tien Phong Commercial Joint Stock Bank", "TPBank"),
                new BankOptionVm("STB", "Saigon Thuong Tin Commercial Joint Stock Bank", "Sacombank"),
                new BankOptionVm("HDB", "Ho Chi Minh City Development Joint Stock Commercial Bank", "HDBank"),
                new BankOptionVm("VIB", "Vietnam International Commercial Joint Stock Bank", "VIB"),
                new BankOptionVm("MSB", "Vietnam Maritime Commercial Joint Stock Bank", "MSB"),
                new BankOptionVm("OCB", "Orient Commercial Joint Stock Bank", "OCB"),
                new BankOptionVm("SHB", "Saigon - Hanoi Commercial Joint Stock Bank", "SHB"),
                new BankOptionVm("OTHER", "Other bank", "Other")
        );
    }

    private UserEntity getUser(long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new IllegalStateException("User not found."));
    }

    private boolean hasLinkedBank(UserEntity user) {
        return user != null
                && notBlank(user.getBankAccountName())
                && notBlank(user.getBankName())
                && notBlank(user.getBankAccountNo());
    }

    private void validateOwnerName(String ownerName) {
        if (ownerName.length() < 3 || ownerName.length() > 120) {
            throw new IllegalArgumentException("The account holder name must be between 3 and 120 characters.");
        }

        if (!ownerName.matches("^[\\p{L} .'-]+$")) {
            throw new IllegalArgumentException("The account holder name should only contain letters and spaces.");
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