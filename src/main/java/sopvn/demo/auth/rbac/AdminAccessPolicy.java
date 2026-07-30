package sopvn.demo.auth.rbac;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Centralized package-level RBAC for the internal admin website.
 *
 * <p>Important design rule: the dashboard is a shared entry page, not a ninth package.
 * The eight specialist roles map one-to-one to the eight business packages:
 * core, admin, game, payment, promo, risk, support and wallet.</p>
 */
public final class AdminAccessPolicy {

    public static final String PLAYER = "PLAYER";
    public static final String SYS_ADMIN = "SYS_ADMIN";
    public static final String CORE_ADMIN = "CORE_ADMIN";
    public static final String MARKETING_ADMIN = "MARKETING_ADMIN";
    public static final String LEGACY_CMS_ADMIN = "CMS_ADMIN";
    public static final String ADMIN_AUDITOR = "ADMIN_AUDITOR";
    public static final String GAME_MANAGER = "GAME_MANAGER";
    public static final String PAYMENT_ADMIN = "PAYMENT_ADMIN";
    public static final String PROMO_MANAGER = "PROMO_MANAGER";
    public static final String RISK_ANALYST = "RISK_ANALYST";
    public static final String SUPPORT_AGENT = "SUPPORT_AGENT";
    public static final String WALLET_ADMIN = "WALLET_ADMIN";

    private static final Set<String> INTERNAL_ADMIN_ROLES = Set.of(
            SYS_ADMIN,
            CORE_ADMIN,
            ADMIN_AUDITOR,
            GAME_MANAGER,
            PAYMENT_ADMIN,
            PROMO_MANAGER,
            RISK_ANALYST,
            SUPPORT_AGENT,
            WALLET_ADMIN
    );

    private static final Set<String> CLIENT_ROLES = Set.of(
            PLAYER,
            MARKETING_ADMIN,
            LEGACY_CMS_ADMIN
    );

    private static final Map<String, ModuleDescriptor> MODULES = Map.of(
            CORE_ADMIN, new ModuleDescriptor(
                    "CORE",
                    "Core & Access",
                    "Manage accounts, devices, user statuses, internal role assignments, OTP, sessions, and security events.",
                    "/admin/users",
                    "people",
                    List.of(
                            "Manage user accounts and statuses",
                            "Assign exactly one role to each account",
                            "Block or unblock login devices",
                            "Manage the system role table",
                            "Review OTP requests and refresh sessions",
                            "Review security events and login anomalies"
                    )
            ),
            ADMIN_AUDITOR, new ModuleDescriptor(
                    "ADMIN",
                    "Admin Audit",
                    "Monitor administrative actions and audit logs without permission to modify business data.",
                    "/admin/audit_log",
                    "fact_check",
                    List.of(
                            "View audit logs",
                            "View administrative actions",
                            "Filter by operator, role, action, and time",
                            "No permission to modify other packages"
                    )
            ),
            GAME_MANAGER, new ModuleDescriptor(
                    "GAME",
                    "Game Management",
                    "Manage categories, providers, games, assets, configurations, rooms, and jackpots.",
                    "/admin/gameAdmin",
                    "sports_esports",
                    List.of(
                            "Manage games, categories, providers, tags, and assets",
                            "Manage rooms and betting limits",
                            "Manage rule sets, odds profiles, and bindings",
                            "Monitor jackpot configurations and game leaderboards"
                    )
            ),
            PAYMENT_ADMIN, new ModuleDescriptor(
                    "PAYMENT",
                    "Payment Operations",
                    "Manage deposits, withdrawals, gateways, reconciliation, payouts, and payment events.",
                    "/admin/payments/deposits",
                    "payments",
                    List.of(
                            "Monitor and reconcile deposit orders",
                            "Approve or reject withdrawal requests",
                            "Manage deposit packages and withdrawal channels",
                            "Monitor gateways, payout jobs, and payment events"
                    )
            ),
            PROMO_MANAGER, new ModuleDescriptor(
                    "PROMO",
                    "Promotions & VIP",
                    "Manage promotions, missions, claims, VIP tiers, and player progress.",
                    "/admin/promotions",
                    "card_giftcard",
                    List.of(
                            "Create and configure promotions",
                            "Manage missions and progress",
                            "Manage VIP tiers",
                            "Monitor claims and rewards"
                    )
            ),
            RISK_ANALYST, new ModuleDescriptor(
                    "RISK",
                    "Risk Management",
                    "Analyze unusual events, fraud, bonus abuse, and multi-account activity.",
                    "/admin/riskEvent",
                    "security",
                    List.of(
                            "View risk events",
                            "Open, process, and close risk cases",
                            "Flag suspicious accounts",
                            "No permission to modify payment, wallet, or game data"
                    )
            ),
            SUPPORT_AGENT, new ModuleDescriptor(
                    "SUPPORT",
                    "Support Center",
                    "Handle tickets, FAQs, messages, and player support notifications.",
                    "/admin/ticket",
                    "headset_mic",
                    List.of(
                            "View and reply to tickets",
                            "Close support tickets",
                            "Manage FAQs",
                            "Send support notifications"
                    )
            ),
            WALLET_ADMIN, new ModuleDescriptor(
                    "WALLET",
                    "Wallet & Balance",
                    "Manage wallets, ledgers, holds, releases, adjustments, and balance snapshots.",
                    "/admin/wallets",
                    "account_balance_wallet",
                    List.of(
                            "View wallets and ledgers",
                            "Hold or release balances",
                            "Perform manual business adjustments",
                            "Monitor snapshots and reconciliation"
                    )
            )
    );

    private AdminAccessPolicy() {
    }

    public static String normalizeRole(String roleCode) {
        if (roleCode == null) {
            return null;
        }
        String normalized = roleCode.trim().toUpperCase(Locale.ROOT);
        if (normalized.isBlank()) {
            return null;
        }
        if (LEGACY_CMS_ADMIN.equals(normalized) || "MARKETING_PLAYER".equals(normalized)) {
            return MARKETING_ADMIN;
        }
        if ("SYSTEM_ADMIN".equals(normalized) || "SUPER_ADMIN".equals(normalized)) {
            return SYS_ADMIN;
        }
        return normalized;
    }

    public static boolean isKnownRole(String roleCode) {
        String role = normalizeRole(roleCode);
        return role != null && (INTERNAL_ADMIN_ROLES.contains(role) || MARKETING_ADMIN.equals(role) || PLAYER.equals(role));
    }

    public static boolean isClientRole(String roleCode) {
        String role = normalizeRole(roleCode);
        return PLAYER.equals(role) || MARKETING_ADMIN.equals(role);
    }

    public static boolean isInternalAdminRole(String roleCode) {
        String role = normalizeRole(roleCode);
        return role != null && INTERNAL_ADMIN_ROLES.contains(role);
    }

    public static boolean isSysAdmin(String roleCode) {
        return SYS_ADMIN.equals(normalizeRole(roleCode));
    }

    public static boolean canAccessModule(String roleCode, String requiredRole) {
        String role = normalizeRole(roleCode);
        String required = normalizeRole(requiredRole);
        return role != null && required != null && (SYS_ADMIN.equals(role) || required.equals(role));
    }

    public static boolean canAccessPath(String roleCode, String requestPath) {
        String role = normalizeRole(roleCode);
        if (!isInternalAdminRole(role)) {
            return false;
        }
        if (SYS_ADMIN.equals(role)) {
            return true;
        }

        String path = normalizePath(requestPath);
        if (path.equals("/admin/dashboard") || path.equals("/admin/home")) {
            return false;
        }
        if (isSharedAdminPath(path)) {
            return true;
        }

        String requiredRole = requiredRoleForPath(path);
        return requiredRole != null && requiredRole.equals(role);
    }

    /**
     * Returns the specialist role required by a route. Null means shared or unknown.
     * Unknown admin routes are intentionally denied to specialist roles (fail closed).
     */
    public static String requiredRoleForPath(String requestPath) {
        String path = normalizePath(requestPath);

        if (startsWithAny(path,
                "/admin/users",
                "/admin/role",
                "/admin/devices",
                "/admin/event",
                "/admin/OTP",
                "/admin/refresh")) {
            return CORE_ADMIN;
        }

        if (startsWithAny(path,
                "/admin/audit_action",
                "/admin/audit_log")) {
            return ADMIN_AUDITOR;
        }

        if (startsWithAny(path,
                "/admin/payments")) {
            return PAYMENT_ADMIN;
        }

        if (startsWithAny(path,
                "/admin/promotions")) {
            return PROMO_MANAGER;
        }

        if (startsWithAny(path,
                "/admin/risk")) {
            return RISK_ANALYST;
        }

        if (startsWithAny(path,
                "/admin/support",
                "/admin/ticket",
                "/admin/faq",
                "/admin/notification",
                "/admin/deviceToken")) {
            return SUPPORT_AGENT;
        }

        if (startsWithAny(path,
                "/admin/wallets",
                "/api/admin/wallets")) {
            return WALLET_ADMIN;
        }

        if (isGameAdminPath(path)) {
            return GAME_MANAGER;
        }

        return null;
    }

    public static ModuleDescriptor moduleForRole(String roleCode) {
        String role = normalizeRole(roleCode);
        return MODULES.get(role);
    }

    public static String defaultLandingPath(String roleCode) {
        String role = normalizeRole(roleCode);
        if (SYS_ADMIN.equals(role)) {
            return "/admin/dashboard";
        }
        ModuleDescriptor descriptor = MODULES.get(role);
        return descriptor == null ? "/" : descriptor.landingPath();
    }

    public static String displayName(String roleCode) {
        String role = normalizeRole(roleCode);
        if (role == null) return "Unknown";
        return switch (role) {
            case PLAYER -> "Player";
            case MARKETING_ADMIN -> "Marketing Admin";
            case SYS_ADMIN -> "System Admin";
            case CORE_ADMIN -> "Core Admin";
            case ADMIN_AUDITOR -> "Admin Auditor";
            case GAME_MANAGER -> "Game Manager";
            case PAYMENT_ADMIN -> "Payment Admin";
            case PROMO_MANAGER -> "Promo Manager";
            case RISK_ANALYST -> "Risk Analyst";
            case SUPPORT_AGENT -> "Support Agent";
            case WALLET_ADMIN -> "Wallet Admin";
            default -> role;
        };
    }

    private static boolean isSharedAdminPath(String path) {
        return path.equals("/admin")
                || path.equals("/admin/")
                || path.equals("/admin/access-denied");
    }

    private static boolean isGameAdminPath(String path) {
        return startsWithAny(path,
                "/admin/game",
                "/admin/fish",
                "/admin/addFish",
                "/admin/newFish",
                "/admin/updateFish",
                "/admin/jackpot",
                "/admin/listJackpot",
                "/admin/leader",
                "/admin/addLeaderboard",
                "/admin/newLeaderboard",
                "/admin/deleteLeaderBoard",
                "/admin/updateLeaderboard",
                "/admin/roomMembers",
                "/admin/listGame",
                "/admin/addGame",
                "/admin/newGame",
                "/admin/updateGame",
                "/admin/deleteGame",
                "/admin/getProvider",
                "/admin/newCategory",
                "/admin/updateCategory",
                "/admin/deleteGameCategory",
                "/admin/newProvider",
                "/admin/updateProvider",
                "/admin/deleteGameProvider",
                "/admin/newRoom",
                "/admin/updateRoom",
                "/admin/deleteGameRoom",
                "/admin/newTag",
                "/admin/updateTag",
                "/admin/deleteGameTag",
                "/admin/newType",
                "/admin/updateType",
                "/admin/deleteGameType",
                "/admin/newTagMap",
                "/admin/updateTagMap",
                "/admin/deleteGameTagMap");
    }

    private static boolean startsWithAny(String path, String... prefixes) {
        for (String prefix : prefixes) {
            // Several legacy controllers use camelCase route segments such as /admin/gameAdmin
            // and /admin/fishRoomConfig, so a direct prefix check is required in addition to /path/**.
            if (path.equals(prefix) || path.startsWith(prefix + "/") || path.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    private static String normalizePath(String requestPath) {
        if (requestPath == null || requestPath.isBlank()) {
            return "/";
        }
        int queryIndex = requestPath.indexOf('?');
        String path = queryIndex >= 0 ? requestPath.substring(0, queryIndex) : requestPath;
        return path.isBlank() ? "/" : path;
    }

    public record ModuleDescriptor(
            String code,
            String title,
            String description,
            String landingPath,
            String icon,
            List<String> capabilities
    ) {
    }
}
