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
 * Enriches raw database codes in wallet_holds / wallet_ledger_entries with human-readable,
 * professional English business descriptions for admin audit.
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
            dto.setReasonTitle("Hold for Pending Withdrawal Order");
            dto.setReasonDetail(buildWithdrawDetail(request, hold.getRefId()));
            return;
        }

        if ("ADMIN_ACTION".equals(refType)) {
            AdminActionEntity action = adminActionRepository.findById(hold.getRefId()).orElse(null);
            dto.setReasonTitle("Admin Manual Balance Freeze");
            dto.setReasonDetail(action != null && hasText(action.getReason())
                    ? action.getReason()
                    : "Funds manually held by administrator for account verification.");
            return;
        }

        if (type.contains("BET") || "GAME_ROUND".equals(refType)) {
            dto.setReasonTitle("Held for Active Game Wager");
            dto.setReasonDetail("Chips held until game round settles or refunds.");
            return;
        }

        if (type.contains("DISPUTE")) {
            dto.setReasonTitle("Held for Disputed Transaction");
            dto.setReasonDetail("Funds locked temporarily for admin transaction audit.");
            return;
        }

        dto.setReasonTitle("System Hold Record");
        dto.setReasonDetail("Reference Source: " + referenceLabel(hold.getRefType(), hold.getRefId()) + ".");
    }

    public void enrichLedger(WalletLedgerDto dto, WalletLedgerEntryEntity entry) {
        dto.setTypeLabel(ledgerTypeLabel(entry.getType()));
        dto.setDirectionLabel("CREDIT".equalsIgnoreCase(entry.getDirection()) ? "Credit" : "Debit");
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
            case "DEPOSIT" -> "Credited " + amountText + " from completed deposit order.";
            case "WITHDRAW_HOLD" -> "Transferred " + amountText + " from available to held balance for withdrawal processing.";
            case "WITHDRAW_REFUND" -> "Refunded " + amountText + " to available balance due to rejected or failed withdrawal.";
            case "WITHDRAW" -> "Debited " + amountText + " upon withdrawal completion.";
            case "BET" -> "Debited " + amountText + " for game wager.";
            case "WIN" -> "Credited " + amountText + " from game win.";
            case "BONUS" -> "Credited " + amountText + " for promotion bonus.";
            case "PROMO_REVOKE" -> "Revoked " + amountText + " promotion bonus.";
            case "ADMIN_ADJUSTMENT" -> adminAdjustmentDescription(entry, amountText);
            case "HOLD_MANUAL" -> "Admin transferred " + amountText + " from available to held balance.";
            case "HOLD_RELEASE_MANUAL" -> "Admin released " + amountText + " from held balance to available balance.";
            default -> ("CREDIT".equalsIgnoreCase(entry.getDirection()) ? "Credited " : "Debited ")
                    + amountText + " for transaction " + safe(entry.getType()) + ".";
        };
    }

    private String adminAdjustmentDescription(WalletLedgerEntryEntity entry, String amountText) {
        Long walletId = entry.getWallet() != null ? entry.getWallet().getId() : null;
        if (walletId != null) {
            AdminActionEntity action = adminActionRepository.findClosestAction(
                    "WALLET", walletId, "ADJUST_BALANCE", entry.getCreatedAt()).orElse(null);
            if (action != null && hasText(action.getReason())) {
                return ("CREDIT".equalsIgnoreCase(entry.getDirection()) ? "Admin credited " : "Admin debited ")
                        + amountText + ". Reason: " + action.getReason();
            }
        }
        return ("CREDIT".equalsIgnoreCase(entry.getDirection()) ? "Admin credited " : "Admin debited ")
                + amountText + " for manual balance adjustment.";
    }

    private String referenceDetail(WalletLedgerEntryEntity entry) {
        String refType = upper(entry.getRefType());
        Long refId = entry.getRefId();

        if ("DEPOSIT_ORDER".equals(refType) && refId != null) {
            DepositOrderEntity order = depositOrderRepository.findById(refId).orElse(null);
            if (order == null) return "Deposit order not found #" + refId;
            return "Order Code " + safe(order.getOrderCode()) + " • " + safe(order.getGateway())
                    + " • status " + safe(order.getStatus())
                    + (order.getAmount() != null ? " • " + order.getAmount().toPlainString() + " VND" : "");
        }

        if ("WITHDRAW_REQUEST".equals(refType) && refId != null) {
            return buildWithdrawDetail(withdrawRequestRepository.findById(refId).orElse(null), refId);
        }

        if ("WALLET_HOLD".equals(refType) && refId != null) {
            WalletHoldEntity hold = walletHoldRepository.findById(refId).orElse(null);
            if (hold == null) return "Wallet hold record not found #" + refId;
            WalletHoldDto temp = new WalletHoldDto();
            enrichHold(temp, hold);
            String releaseReason = "HOLD_RELEASE_MANUAL".equalsIgnoreCase(entry.getType())
                    ? adminActionRepository.findClosestAction("WALLET_HOLD", refId, "RELEASE_HOLD", entry.getCreatedAt())
                        .map(AdminActionEntity::getReason).orElse(null)
                    : null;
            if (hasText(releaseReason)) {
                return temp.getReasonTitle() + " • Release reason: " + releaseReason;
            }
            return temp.getReasonTitle() + " • " + safe(temp.getReasonDetail());
        }

        if ("ADMIN_ACTION".equals(refType) && refId != null) {
            if ("ADMIN_ADJUSTMENT".equalsIgnoreCase(entry.getType())) {
                return "Transaction performed by admin user #" + refId
                        + ". Adjustment reason specified in description.";
            }
            AdminActionEntity action = adminActionRepository.findById(refId).orElse(null);
            if (action != null) return safe(action.getActionType()) + " • " + safe(action.getReason());
        }

        if ("GAME_ROUND".equals(refType) || "ROUND".equals(refType)) {
            return "Transaction generated from game round #" + refId;
        }

        return "Technical reference for audit trail and idempotency.";
    }

    private String buildWithdrawDetail(WithdrawRequestEntity request, Long refId) {
        if (request == null) return "Withdrawal request not found #" + refId;
        StringBuilder detail = new StringBuilder("Withdrawal request #")
                .append(request.getId())
                .append(" • status ")
                .append(safe(request.getStatus()));
        if (request.getAmountChip() != null) {
            detail.append(" • ").append(formatChip(request.getAmountChip())).append(" CHIP");
        }
        if (hasText(request.getBankName()) || hasText(request.getBankAccountNo())) {
            detail.append(" • ").append(safe(request.getBankName()));
            if (hasText(request.getBankAccountNo())) detail.append(" ****").append(last4(request.getBankAccountNo()));
        }
        if (hasText(request.getNote())) detail.append(" • Note: ").append(request.getNote());
        return detail.toString();
    }

    private String holdTypeLabel(String type) {
        return switch (upper(type)) {
            case "WITHDRAW", "WITHDRAWAL", "WITHDRAW_REQUEST", "WITHDRAW_ORDER" -> "Withdrawal Hold";
            case "MANUAL_HOLD" -> "Admin Manual Hold";
            case "BET", "BET_HOLD" -> "Wager Pending Hold";
            case "DISPUTE" -> "Dispute Hold";
            default -> safe(type);
        };
    }

    private String holdStatusLabel(String status) {
        return switch (upper(status)) {
            case "ACTIVE", "HELD" -> "Held";
            case "PENDING" -> "Pending";
            case "RELEASED" -> "Released";
            case "CONSUMED" -> "Consumed";
            case "CANCELLED" -> "Cancelled";
            case "EXPIRED" -> "Expired";
            default -> safe(status);
        };
    }

    private String ledgerTypeLabel(String type) {
        return switch (upper(type)) {
            case "DEPOSIT" -> "Deposit";
            case "WITHDRAW_HOLD" -> "Withdrawal Hold";
            case "WITHDRAW_REFUND" -> "Withdrawal Refund";
            case "WITHDRAW" -> "Withdrawal";
            case "BET" -> "Wager";
            case "WIN" -> "Game Win";
            case "BONUS" -> "Bonus";
            case "PROMO_REVOKE" -> "Bonus Revoke";
            case "ADMIN_ADJUSTMENT" -> "Admin Adjustment";
            case "HOLD_MANUAL" -> "Admin Hold";
            case "HOLD_RELEASE_MANUAL" -> "Admin Release";
            default -> safe(type);
        };
    }

    private String balanceBucket(String type, String direction) {
        return switch (upper(type)) {
            case "WITHDRAW_HOLD", "HOLD_MANUAL" -> "Available → Held";
            case "WITHDRAW_REFUND", "HOLD_RELEASE_MANUAL" -> "Held → Available";
            default -> "CREDIT".equalsIgnoreCase(direction) ? "Increase Available Balance" : "Decrease Available Balance";
        };
    }

    private String referenceLabel(String refType, Long refId) {
        String label = switch (upper(refType)) {
            case "DEPOSIT_ORDER" -> "Deposit Order";
            case "WITHDRAW_REQUEST", "WITHDRAW_ORDER" -> "Withdrawal Order";
            case "WALLET_HOLD" -> "Wallet Hold";
            case "ADMIN_ACTION" -> "Admin Action";
            case "GAME_ROUND", "ROUND" -> "Game Round";
            case "PROMOTION", "PROMO_REWARD", "USER_PROMOTION" -> "Promotion";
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
        return NumberFormat.getIntegerInstance(Locale.US).format(amount);
    }

    private String last4(String value) {
        String clean = value == null ? "" : value.replaceAll("\\s+", "");
        return clean.length() <= 4 ? clean : clean.substring(clean.length() - 4);
    }

    private String upper(String value) { return value == null ? "" : value.trim().toUpperCase(Locale.ROOT); }
    private String safe(String value) { return hasText(value) ? value.trim() : "N/A"; }
    private boolean hasText(String value) { return value != null && !value.trim().isEmpty(); }
}
