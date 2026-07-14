package sopvn.demo.wallet.service;

import java.text.NumberFormat;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import sopvn.demo.admin.entity.AdminActionEntity;
import sopvn.demo.admin.repository.AdminActionRepository;
import sopvn.demo.payment.entity.DepositOrderEntity;
import sopvn.demo.payment.entity.WithdrawRequestEntity;
import sopvn.demo.payment.repository.DepositOrderRepository;
import sopvn.demo.payment.repository.WithdrawRequestRepository;
import sopvn.demo.wallet.dto.WalletHoldDto;
import sopvn.demo.wallet.dto.WalletLedgerDto;
import sopvn.demo.wallet.entity.WalletHoldEntity;
import sopvn.demo.wallet.entity.WalletLedgerEntryEntity;
import sopvn.demo.wallet.repository.WalletHoldRepository;

/**
 * Chuyển các mã kỹ thuật trong wallet_holds / wallet_ledger_entries thành nội dung
 * nghiệp vụ dễ đọc. Không thay đổi database; lý do được lấy từ bản ghi tham chiếu.
 */
@Service
@Transactional(readOnly = true)
public class WalletAuditDetailService {

    @Autowired private WithdrawRequestRepository withdrawRequestRepository;
    @Autowired private DepositOrderRepository depositOrderRepository;
    @Autowired private AdminActionRepository adminActionRepository;
    @Autowired private WalletHoldRepository walletHoldRepository;

    public void enrichHold(WalletHoldDto dto, WalletHoldEntity hold) {
        dto.setHoldTypeLabel(holdTypeLabel(hold.getHoldType()));
        dto.setStatusLabel(holdStatusLabel(hold.getStatus()));
        dto.setReferenceLabel(referenceLabel(hold.getRefType(), hold.getRefId()));
        dto.setReferenceUrl(referenceUrl(hold.getRefType(), hold.getRefId()));

        String type = upper(hold.getHoldType());
        String refType = upper(hold.getRefType());

        if ("WITHDRAW_REQUEST".equals(refType)) {
            WithdrawRequestEntity request = withdrawRequestRepository.findById(hold.getRefId()).orElse(null);
            dto.setReasonTitle("Giữ tiền để chờ xử lý lệnh rút");
            dto.setReasonDetail(buildWithdrawDetail(request, hold.getRefId()));
            return;
        }

        if ("ADMIN_ACTION".equals(refType)) {
            AdminActionEntity action = adminActionRepository.findById(hold.getRefId()).orElse(null);
            dto.setReasonTitle("Admin tạm khóa số dư");
            dto.setReasonDetail(action != null && hasText(action.getReason())
                    ? action.getReason()
                    : "Khoản tiền được giữ thủ công bởi quản trị viên để kiểm tra tài khoản.");
            return;
        }

        if (type.contains("BET") || "GAME_ROUND".equals(refType)) {
            dto.setReasonTitle("Giữ tiền cho ván cược đang xử lý");
            dto.setReasonDetail("CHIP được tạm giữ đến khi ván cược có kết quả hoặc được hoàn tiền.");
            return;
        }

        if (type.contains("DISPUTE")) {
            dto.setReasonTitle("Giữ tiền do giao dịch đang tranh chấp");
            dto.setReasonDetail("Khoản tiền được khóa tạm thời để admin kiểm tra giao dịch liên quan.");
            return;
        }

        dto.setReasonTitle("Khoản tiền đang được hệ thống tạm giữ");
        dto.setReasonDetail("Nguồn tham chiếu: " + referenceLabel(hold.getRefType(), hold.getRefId()) + ".");
    }

    public void enrichLedger(WalletLedgerDto dto, WalletLedgerEntryEntity entry) {
        dto.setTypeLabel(ledgerTypeLabel(entry.getType()));
        dto.setDirectionLabel("CREDIT".equalsIgnoreCase(entry.getDirection()) ? "Cộng" : "Trừ");
        dto.setBalanceBucket(balanceBucket(entry.getType(), entry.getDirection()));
        dto.setDescription(ledgerDescription(entry));
        if ("ADMIN_ADJUSTMENT".equalsIgnoreCase(entry.getType())
                && "ADMIN_ACTION".equalsIgnoreCase(entry.getRefType())) {
            dto.setReferenceLabel("Admin user #" + entry.getRefId());
            dto.setReferenceUrl(null);
        } else {
            dto.setReferenceLabel(referenceLabel(entry.getRefType(), entry.getRefId()));
            dto.setReferenceUrl(referenceUrl(entry.getRefType(), entry.getRefId()));
        }
        dto.setReferenceDetail(referenceDetail(entry));
    }

    private String ledgerDescription(WalletLedgerEntryEntity entry) {
        String type = upper(entry.getType());
        long amount = entry.getAmount() == null ? 0L : entry.getAmount();
        String amountText = formatChip(amount) + " CHIP";

        return switch (type) {
            case "DEPOSIT" -> "Cộng " + amountText + " từ đơn nạp đã thanh toán.";
            case "WITHDRAW_HOLD" -> "Chuyển " + amountText + " từ số dư khả dụng sang số dư đang giữ để chờ xử lý rút.";
            case "WITHDRAW_REFUND" -> "Hoàn lại " + amountText + " vào số dư khả dụng do lệnh rút bị từ chối hoặc thanh toán lỗi.";
            case "WITHDRAW" -> "Trừ " + amountText + " sau khi hoàn tất lệnh rút.";
            case "BET" -> "Trừ " + amountText + " cho lượt cược/ván game.";
            case "WIN" -> "Cộng " + amountText + " tiền thắng từ ván game.";
            case "BONUS" -> "Cộng " + amountText + " tiền thưởng hoặc khuyến mãi.";
            case "PROMO_REVOKE" -> "Thu hồi " + amountText + " tiền thưởng do không còn đủ điều kiện khuyến mãi.";
            case "ADMIN_ADJUSTMENT" -> adminAdjustmentDescription(entry, amountText);
            case "HOLD_MANUAL" -> "Admin chuyển " + amountText + " từ số dư khả dụng sang số dư đang giữ.";
            case "HOLD_RELEASE_MANUAL" -> "Admin giải phóng " + amountText + " từ số dư đang giữ về số dư khả dụng.";
            default -> ("CREDIT".equalsIgnoreCase(entry.getDirection()) ? "Cộng " : "Trừ ")
                    + amountText + " cho giao dịch " + safe(entry.getType()) + ".";
        };
    }

    private String adminAdjustmentDescription(WalletLedgerEntryEntity entry, String amountText) {
        Long walletId = entry.getWallet() != null ? entry.getWallet().getId() : null;
        if (walletId != null) {
            AdminActionEntity action = adminActionRepository.findClosestAction(
                    "WALLET", walletId, "ADJUST_BALANCE", entry.getCreatedAt()).orElse(null);
            if (action != null && hasText(action.getReason())) {
                return ("CREDIT".equalsIgnoreCase(entry.getDirection()) ? "Admin cộng " : "Admin trừ ")
                        + amountText + ". Lý do: " + action.getReason();
            }
        }
        return ("CREDIT".equalsIgnoreCase(entry.getDirection()) ? "Admin cộng " : "Admin trừ ")
                + amountText + " để điều chỉnh số dư.";
    }

    private String referenceDetail(WalletLedgerEntryEntity entry) {
        String refType = upper(entry.getRefType());
        Long refId = entry.getRefId();

        if ("DEPOSIT_ORDER".equals(refType) && refId != null) {
            DepositOrderEntity order = depositOrderRepository.findById(refId).orElse(null);
            if (order == null) return "Không tìm thấy đơn nạp #" + refId;
            return "Mã " + safe(order.getOrderCode()) + " • " + safe(order.getGateway())
                    + " • trạng thái " + safe(order.getStatus())
                    + (order.getAmount() != null ? " • " + order.getAmount().toPlainString() + " VND" : "");
        }

        if ("WITHDRAW_REQUEST".equals(refType) && refId != null) {
            return buildWithdrawDetail(withdrawRequestRepository.findById(refId).orElse(null), refId);
        }

        if ("WALLET_HOLD".equals(refType) && refId != null) {
            WalletHoldEntity hold = walletHoldRepository.findById(refId).orElse(null);
            if (hold == null) return "Không tìm thấy khoản giữ tiền #" + refId;
            WalletHoldDto temp = new WalletHoldDto();
            enrichHold(temp, hold);
            String releaseReason = "HOLD_RELEASE_MANUAL".equalsIgnoreCase(entry.getType())
                    ? adminActionRepository.findClosestAction("WALLET_HOLD", refId, "RELEASE_HOLD", entry.getCreatedAt())
                        .map(AdminActionEntity::getReason).orElse(null)
                    : null;
            if (hasText(releaseReason)) {
                return temp.getReasonTitle() + " • Lý do giải phóng: " + releaseReason;
            }
            return temp.getReasonTitle() + " • " + safe(temp.getReasonDetail());
        }

        if ("ADMIN_ACTION".equals(refType) && refId != null) {
            if ("ADMIN_ADJUSTMENT".equalsIgnoreCase(entry.getType())) {
                return "Giao dịch được thực hiện bởi admin user #" + refId
                        + ". Lý do điều chỉnh được hiển thị trong phần mô tả.";
            }
            AdminActionEntity action = adminActionRepository.findById(refId).orElse(null);
            if (action != null) return safe(action.getActionType()) + " • " + safe(action.getReason());
        }

        if ("GAME_ROUND".equals(refType) || "ROUND".equals(refType)) {
            return "Giao dịch phát sinh từ ván game #" + refId;
        }

        return "Tham chiếu kỹ thuật dùng để truy vết và chống xử lý trùng.";
    }

    private String buildWithdrawDetail(WithdrawRequestEntity request, Long refId) {
        if (request == null) return "Không tìm thấy lệnh rút #" + refId;
        StringBuilder detail = new StringBuilder("Lệnh rút #")
                .append(request.getId())
                .append(" • trạng thái ")
                .append(safe(request.getStatus()));
        if (request.getAmountChip() != null) {
            detail.append(" • ").append(formatChip(request.getAmountChip())).append(" CHIP");
        }
        if (hasText(request.getBankName()) || hasText(request.getBankAccountNo())) {
            detail.append(" • ").append(safe(request.getBankName()));
            if (hasText(request.getBankAccountNo())) detail.append(" ****").append(last4(request.getBankAccountNo()));
        }
        if (hasText(request.getNote())) detail.append(" • Ghi chú: ").append(request.getNote());
        return detail.toString();
    }

    private String holdTypeLabel(String type) {
        return switch (upper(type)) {
            case "WITHDRAW", "WITHDRAWAL", "WITHDRAW_REQUEST", "WITHDRAW_ORDER" -> "Giữ cho lệnh rút tiền";
            case "MANUAL_HOLD" -> "Admin tạm khóa";
            case "BET", "BET_HOLD" -> "Chờ kết quả cược";
            case "DISPUTE" -> "Đang tranh chấp";
            default -> safe(type);
        };
    }

    private String holdStatusLabel(String status) {
        return switch (upper(status)) {
            case "ACTIVE", "HELD" -> "Đang giữ";
            case "PENDING" -> "Đang xử lý";
            case "RELEASED" -> "Đã hoàn lại";
            case "CONSUMED" -> "Đã dùng để chi trả";
            case "CANCELLED" -> "Đã hủy";
            case "EXPIRED" -> "Đã hết hạn";
            default -> safe(status);
        };
    }

    private String ledgerTypeLabel(String type) {
        return switch (upper(type)) {
            case "DEPOSIT" -> "Nạp tiền";
            case "WITHDRAW_HOLD" -> "Giữ tiền rút";
            case "WITHDRAW_REFUND" -> "Hoàn tiền rút";
            case "WITHDRAW" -> "Rút tiền";
            case "BET" -> "Đặt cược";
            case "WIN" -> "Tiền thắng";
            case "BONUS" -> "Tiền thưởng";
            case "PROMO_REVOKE" -> "Thu hồi thưởng";
            case "ADMIN_ADJUSTMENT" -> "Admin điều chỉnh";
            case "HOLD_MANUAL" -> "Admin giữ tiền";
            case "HOLD_RELEASE_MANUAL" -> "Admin giải phóng";
            default -> safe(type);
        };
    }

    private String balanceBucket(String type, String direction) {
        return switch (upper(type)) {
            case "WITHDRAW_HOLD", "HOLD_MANUAL" -> "Khả dụng → Đang giữ";
            case "WITHDRAW_REFUND", "HOLD_RELEASE_MANUAL" -> "Đang giữ → Khả dụng";
            default -> "CREDIT".equalsIgnoreCase(direction) ? "Tăng số dư khả dụng" : "Giảm số dư khả dụng";
        };
    }

    private String referenceLabel(String refType, Long refId) {
        String label = switch (upper(refType)) {
            case "DEPOSIT_ORDER" -> "Đơn nạp";
            case "WITHDRAW_REQUEST", "WITHDRAW_ORDER" -> "Lệnh rút tiền";
            case "WALLET_HOLD" -> "Khoản giữ tiền";
            case "ADMIN_ACTION" -> "Thao tác admin";
            case "GAME_ROUND", "ROUND" -> "Ván game";
            case "PROMOTION", "PROMO_REWARD", "USER_PROMOTION" -> "Khuyến mãi";
            default -> safe(refType);
        };
        return label;
    }

    private String referenceUrl(String refType, Long refId) {
        if (refId == null) return null;
        return switch (upper(refType)) {
            case "DEPOSIT_ORDER" -> "/admin/payments/deposits?keyword=" + refId + "&status=ALL";
            case "WITHDRAW_REQUEST" -> "/admin/payments/withdraws?keyword=" + refId + "&status=ALL";
            case "WALLET_HOLD" -> "/admin/wallets/holds?keyword=" + refId + "&status=ALL";
            default -> null;
        };
    }

    private String formatChip(long amount) {
        return NumberFormat.getIntegerInstance(new Locale("vi", "VN")).format(amount);
    }

    private String last4(String value) {
        String clean = value == null ? "" : value.replaceAll("\\s+", "");
        return clean.length() <= 4 ? clean : clean.substring(clean.length() - 4);
    }

    private String upper(String value) { return value == null ? "" : value.trim().toUpperCase(Locale.ROOT); }
    private String safe(String value) { return hasText(value) ? value.trim() : "N/A"; }
    private boolean hasText(String value) { return value != null && !value.trim().isEmpty(); }
}
