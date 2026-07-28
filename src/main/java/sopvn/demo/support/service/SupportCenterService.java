package sopvn.demo.support.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class SupportCenterService {

    @PersistenceContext(unitName = "core")
    private EntityManager em;

    public FaqPageVm buildFaqPage(String activeCategory) {
        Map<String, Long> counters = new LinkedHashMap<>();

        List<?> catRows = em.createNativeQuery("""
                SELECT category, COUNT(1)
                FROM support.faqs
                WHERE is_active = 1
                GROUP BY category
                ORDER BY category ASC
                """).getResultList();

        for (Object rowObj : catRows) {
            Object[] r = (Object[]) rowObj;
            counters.put(toStr(r[0]), toLong(r[1]) == null ? 0L : toLong(r[1]));
        }

        List<FaqVm> items = new ArrayList<>();

        Query q = em.createNativeQuery("""
                SELECT id, category, question, answer, display_order
                FROM support.faqs
                WHERE is_active = 1
                  AND (:category IS NULL OR :category = '' OR category = :category)
                ORDER BY display_order ASC, id DESC
                """);
        q.setParameter("category", emptyToNull(activeCategory));

        for (Object rowObj : q.getResultList()) {
            Object[] r = (Object[]) rowObj;
            items.add(new FaqVm(
                    toLong(r[0]),
                    toStr(r[1]),
                    toStr(r[2]),
                    toStr(r[3]),
                    toInt(r[4])
            ));
        }

        return new FaqPageVm(emptyToNull(activeCategory), counters, items);
    }

    public TicketListVm buildTickets(Long userId) {
        List<TicketVm> tickets = new ArrayList<>();

        Query q = em.createNativeQuery("""
                SELECT t.id, t.category, t.subject, t.status, t.priority, t.created_at, t.closed_at,
                       COUNT(m.id) AS message_count
                FROM support.support_tickets t
                LEFT JOIN support.ticket_messages m ON m.ticket_id = t.id
                WHERE t.user_id = :uid
                GROUP BY t.id, t.category, t.subject, t.status, t.priority, t.created_at, t.closed_at
                ORDER BY t.created_at DESC, t.id DESC
                """);
        q.setParameter("uid", userId);

        long open = 0;
        long processing = 0;
        long resolved = 0;

        for (Object rowObj : q.getResultList()) {
            Object[] r = (Object[]) rowObj;
            String status = toStr(r[3]);

            if ("OPEN".equalsIgnoreCase(status)) {
                open++;
            } else if ("IN_PROGRESS".equalsIgnoreCase(status)) {
                processing++;
            } else if ("RESOLVED".equalsIgnoreCase(status) || "CLOSED".equalsIgnoreCase(status)) {
                resolved++;
            }

            tickets.add(new TicketVm(
                    toLong(r[0]),
                    toStr(r[1]),
                    toStr(r[2]),
                    status,
                    statusLabel(status),
                    toStr(r[4]),
                    toLocalDateTime(r[5]),
                    toLocalDateTime(r[6]),
                    toLong(r[7]) == null ? 0L : toLong(r[7])
            ));
        }

        return new TicketListVm(tickets.size(), open, processing, resolved, tickets);
    }

    public TicketDetailVm buildTicketDetail(Long userId, Long ticketId) {
        Query tq = em.createNativeQuery("""
                SELECT t.id, t.category, t.subject, t.status, t.priority, t.created_at, t.closed_at,
                       COUNT(m.id) AS message_count
                FROM support.support_tickets t
                LEFT JOIN support.ticket_messages m ON m.ticket_id = t.id
                WHERE t.id = :ticketId AND t.user_id = :uid
                GROUP BY t.id, t.category, t.subject, t.status, t.priority, t.created_at, t.closed_at
                """);
        tq.setParameter("ticketId", ticketId);
        tq.setParameter("uid", userId);

        List<?> ticketRows = tq.getResultList();
        if (ticketRows.isEmpty()) {
            throw new IllegalArgumentException("No support requests were found, or you do not have permission to view them.");
        }

        Object[] tr = (Object[]) ticketRows.get(0);
        String status = toStr(tr[3]);

        TicketVm ticket = new TicketVm(
                toLong(tr[0]),
                toStr(tr[1]),
                toStr(tr[2]),
                status,
                statusLabel(status),
                toStr(tr[4]),
                toLocalDateTime(tr[5]),
                toLocalDateTime(tr[6]),
                toLong(tr[7]) == null ? 0L : toLong(tr[7])
        );

        List<TicketMessageVm> messages = new ArrayList<>();

        Query mq = em.createNativeQuery("""
                SELECT id, sender_type, message, created_at
                FROM support.ticket_messages
                WHERE ticket_id = :ticketId
                ORDER BY created_at ASC, id ASC
                """);
        mq.setParameter("ticketId", ticketId);

        for (Object rowObj : mq.getResultList()) {
            Object[] r = (Object[]) rowObj;
            String sender = toStr(r[1]);

            messages.add(new TicketMessageVm(
                    toLong(r[0]),
                    sender,
                    "ADMIN".equalsIgnoreCase(sender),
                    toStr(r[2]),
                    toLocalDateTime(r[3])
            ));
        }

        List<TicketAttachmentVm> attachments = new ArrayList<>();

        Query aq = em.createNativeQuery("""
                SELECT id, file_url, created_at
                FROM support.ticket_attachments
                WHERE ticket_id = :ticketId
                ORDER BY created_at DESC, id DESC
                """);
        aq.setParameter("ticketId", ticketId);

        for (Object rowObj : aq.getResultList()) {
            Object[] r = (Object[]) rowObj;
            String url = toStr(r[1]);

            attachments.add(new TicketAttachmentVm(
                    toLong(r[0]),
                    url,
                    fileNameFromUrl(url),
                    toLocalDateTime(r[2])
            ));
        }

        return new TicketDetailVm(ticket, messages, attachments);
    }

    @Transactional
    public Long createTicket(Long userId,
                             String category,
                             String subject,
                             String message,
                             MultipartFile file) {
        String cleanCategory = defaultText(category, "OTHER").trim().toUpperCase(Locale.ROOT);
        String cleanSubject = defaultText(subject, "").trim();
        String cleanMessage = defaultText(message, "").trim();

        if (cleanSubject.length() < 5) {
            throw new IllegalArgumentException("Support titles must have at least 5 characters.");
        }

        if (cleanMessage.length() < 2) {
            throw new IllegalArgumentException("Support content must contain at least two characters.");
        }

        Query insertTicket = em.createNativeQuery("""
                INSERT INTO support.support_tickets (user_id, category, subject, status, priority, created_at)
                OUTPUT INSERTED.id
                VALUES (:uid, :category, :subject, N'OPEN', N'LOW', SYSUTCDATETIME())
                """);
        insertTicket.setParameter("uid", userId);
        insertTicket.setParameter("category", cleanCategory);
        insertTicket.setParameter("subject", cleanSubject);

        Long ticketId = toLong(insertTicket.getSingleResult());

        Query insertMessage = em.createNativeQuery("""
                INSERT INTO support.ticket_messages (ticket_id, sender_type, message, created_at)
                VALUES (:ticketId, N'USER', :message, SYSUTCDATETIME())
                """);
        insertMessage.setParameter("ticketId", ticketId);
        insertMessage.setParameter("message", cleanMessage);
        insertMessage.executeUpdate();

        saveAttachmentIfAny(ticketId, file);

        return ticketId;
    }

    @Transactional
    public void addUserMessage(Long userId,
                               Long ticketId,
                               String message,
                               MultipartFile file) {
        ensureOwnTicket(userId, ticketId);

        String cleanMessage = defaultText(message, "").trim();
        boolean hasFile = file != null && !file.isEmpty();

        if (cleanMessage.length() < 2 && !hasFile) {
            throw new IllegalArgumentException("You need to enter content or attach a file.");
        }

        if (!cleanMessage.isBlank()) {
            Query insertMessage = em.createNativeQuery("""
                    INSERT INTO support.ticket_messages (ticket_id, sender_type, message, created_at)
                    VALUES (:ticketId, N'USER', :message, SYSUTCDATETIME())
                    """);
            insertMessage.setParameter("ticketId", ticketId);
            insertMessage.setParameter("message", cleanMessage);
            insertMessage.executeUpdate();
        }

        saveAttachmentIfAny(ticketId, file);

        Query reopen = em.createNativeQuery("""
                UPDATE support.support_tickets
                SET status = CASE WHEN status = N'RESOLVED' THEN N'OPEN' ELSE status END,
                    closed_at = CASE WHEN status = N'RESOLVED' THEN NULL ELSE closed_at END
                WHERE id = :ticketId AND user_id = :uid
                """);
        reopen.setParameter("ticketId", ticketId);
        reopen.setParameter("uid", userId);
        reopen.executeUpdate();
    }

    public MailboxVm buildMailbox(Long userId) {
        List<NotificationVm> notifications = new ArrayList<>();

        Query q = em.createNativeQuery("""
                SELECT n.id, n.type, n.title, n.body, n.payload_json, n.created_at,
                       ISNULL(r.is_read, 0) AS is_read,
                       r.read_at
                FROM support.notifications n
                LEFT JOIN support.notification_receipts r
                  ON r.notification_id = n.id AND r.user_id = :uid
                ORDER BY n.created_at DESC, n.id DESC
                """);
        q.setParameter("uid", userId);

        for (Object rowObj : q.getResultList()) {
            Object[] r = (Object[]) rowObj;

            notifications.add(new NotificationVm(
                    toLong(r[0]),
                    toStr(r[1]),
                    toStr(r[2]),
                    toStr(r[3]),
                    toStr(r[4]),
                    toLocalDateTime(r[5]),
                    toBool(r[6]),
                    toLocalDateTime(r[7])
            ));
        }

        long unread = notifications.stream().filter(n -> !n.read()).count();

        return new MailboxVm(notifications, unread, notifications.size());
    }

    @Transactional
    public void markNotificationRead(Long userId, Long notificationId) {
        Query update = em.createNativeQuery("""
                UPDATE support.notification_receipts
                SET is_read = 1, read_at = SYSUTCDATETIME()
                WHERE notification_id = :notificationId AND user_id = :uid
                """);
        update.setParameter("notificationId", notificationId);
        update.setParameter("uid", userId);

        int updated = update.executeUpdate();

        if (updated <= 0) {
            Query insert = em.createNativeQuery("""
                    INSERT INTO support.notification_receipts (notification_id, user_id, is_read, read_at, created_at)
                    SELECT :notificationId, :uid, 1, SYSUTCDATETIME(), SYSUTCDATETIME()
                    WHERE NOT EXISTS (
                        SELECT 1
                        FROM support.notification_receipts
                        WHERE notification_id = :notificationId AND user_id = :uid
                    )
                    """);
            insert.setParameter("notificationId", notificationId);
            insert.setParameter("uid", userId);
            insert.executeUpdate();
        }
    }

    @Transactional
    public void markAllNotificationsRead(Long userId) {
        Query update = em.createNativeQuery("""
                UPDATE support.notification_receipts
                SET is_read = 1, read_at = SYSUTCDATETIME()
                WHERE user_id = :uid
                """);
        update.setParameter("uid", userId);
        update.executeUpdate();

        Query insertMissing = em.createNativeQuery("""
                INSERT INTO support.notification_receipts (notification_id, user_id, is_read, read_at, created_at)
                SELECT n.id, :uid, 1, SYSUTCDATETIME(), SYSUTCDATETIME()
                FROM support.notifications n
                WHERE NOT EXISTS (
                    SELECT 1
                    FROM support.notification_receipts r
                    WHERE r.notification_id = n.id AND r.user_id = :uid
                )
                """);
        insertMissing.setParameter("uid", userId);
        insertMissing.executeUpdate();
    }
    
    
    @Transactional
    public void deleteTicketConversation(Long userId, Long ticketId) {
        ensureOwnTicket(userId, ticketId);

        Query deleteAttachments = em.createNativeQuery("""
                DELETE FROM support.ticket_attachments
                WHERE ticket_id = :ticketId
                """);
        deleteAttachments.setParameter("ticketId", ticketId);
        deleteAttachments.executeUpdate();

        Query deleteMessages = em.createNativeQuery("""
                DELETE FROM support.ticket_messages
                WHERE ticket_id = :ticketId
                """);
        deleteMessages.setParameter("ticketId", ticketId);
        deleteMessages.executeUpdate();

        Query deleteTicket = em.createNativeQuery("""
                DELETE FROM support.support_tickets
                WHERE id = :ticketId AND user_id = :uid
                """);
        deleteTicket.setParameter("ticketId", ticketId);
        deleteTicket.setParameter("uid", userId);

        int deleted = deleteTicket.executeUpdate();

        if (deleted <= 0) {
            throw new IllegalArgumentException("No conversation found to delete.");
        }
    }
    

    private void ensureOwnTicket(Long userId, Long ticketId) {
        Query q = em.createNativeQuery("""
                SELECT COUNT(1)
                FROM support.support_tickets
                WHERE id = :ticketId AND user_id = :uid
                """);
        q.setParameter("ticketId", ticketId);
        q.setParameter("uid", userId);

        Number count = (Number) q.getSingleResult();

        if (count.longValue() <= 0) {
            throw new IllegalArgumentException("No support requests were found, or you do not have the necessary permissions.");
        }
    }

    private void saveAttachmentIfAny(Long ticketId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return;
        }

        try {
            String original = file.getOriginalFilename() == null ? "file" : file.getOriginalFilename();
            String safeName = original.replaceAll("[^a-zA-Z0-9._-]", "_");
            String finalName = UUID.randomUUID() + "_" + safeName;

            Path dir = Paths.get(System.getProperty("user.dir"), "uploads", "support")
                    .toAbsolutePath()
                    .normalize();

            Files.createDirectories(dir);

            Path target = dir.resolve(finalName).normalize();

            file.transferTo(target.toFile());

            String fileUrl = "/uploads/support/" + finalName;

            Query q = em.createNativeQuery("""
                    INSERT INTO support.ticket_attachments (ticket_id, file_url, created_at)
                    VALUES (:ticketId, :fileUrl, SYSUTCDATETIME())
                    """);
            q.setParameter("ticketId", ticketId);
            q.setParameter("fileUrl", fileUrl);
            q.executeUpdate();

        } catch (IOException ex) {
            throw new IllegalArgumentException("Unable to upload attachment: " + ex.getMessage());
        }
    }

    private String statusLabel(String status) {
        if (status == null) {
            return "Hollow";
        }

        return switch (status.toUpperCase(Locale.ROOT)) {
            case "OPEN" -> "Newly opened";
            case "IN_PROGRESS" -> "processing";
            case "RESOLVED" -> "processed";
            case "CLOSED" -> "closed";
            default -> status;
        };
    }

    private String fileNameFromUrl(String url) {
        if (url == null || url.isBlank()) {
            return "file";
        }

        int idx = url.lastIndexOf('/');
        if (idx >= 0 && idx + 1 < url.length()) {
            return url.substring(idx + 1);
        }

        return url;
    }

    private String emptyToNull(String v) {
        if (v == null || v.trim().isEmpty()) {
            return null;
        }

        return v.trim();
    }

    private String defaultText(String v, String d) {
        if (v == null || v.trim().isEmpty()) {
            return d;
        }

        return v;
    }

    private String toStr(Object v) {
        return v == null ? "" : String.valueOf(v);
    }

    private Long toLong(Object v) {
        if (v == null) {
            return null;
        }

        if (v instanceof Number n) {
            return n.longValue();
        }

        if (v instanceof BigInteger b) {
            return b.longValue();
        }

        return Long.parseLong(String.valueOf(v));
    }

    private Integer toInt(Object v) {
        if (v == null) {
            return 0;
        }

        if (v instanceof Number n) {
            return n.intValue();
        }

        return Integer.parseInt(String.valueOf(v));
    }

    private Boolean toBool(Object v) {
        if (v == null) {
            return false;
        }

        if (v instanceof Boolean b) {
            return b;
        }

        if (v instanceof Number n) {
            return n.intValue() == 1;
        }

        String s = String.valueOf(v);
        return "true".equalsIgnoreCase(s) || "1".equals(s);
    }

    private LocalDateTime toLocalDateTime(Object v) {
        if (v == null) {
            return null;
        }

        if (v instanceof LocalDateTime t) {
            return t;
        }

        if (v instanceof Timestamp ts) {
            return ts.toLocalDateTime();
        }

        if (v instanceof Date d) {
            return new Timestamp(d.getTime()).toLocalDateTime();
        }

        return LocalDateTime.parse(String.valueOf(v).replace(" ", "T"));
    }

    public record FaqPageVm(
            String activeCategory,
            Map<String, Long> categoryCounters,
            List<FaqVm> items
    ) {
    }

    public record FaqVm(
            Long id,
            String category,
            String question,
            String answer,
            Integer displayOrder
    ) {
    }

    public record TicketListVm(
            long totalCount,
            long openCount,
            long processingCount,
            long resolvedCount,
            List<TicketVm> tickets
    ) {
    }

    public record TicketVm(
            Long id,
            String category,
            String subject,
            String status,
            String statusLabel,
            String priority,
            LocalDateTime createdAt,
            LocalDateTime closedAt,
            long messageCount
    ) {
    }

    public record TicketDetailVm(
            TicketVm ticket,
            List<TicketMessageVm> messages,
            List<TicketAttachmentVm> attachments
    ) {
    }

    public record TicketMessageVm(
            Long id,
            String senderType,
            boolean admin,
            String message,
            LocalDateTime createdAt
    ) {
    }

    public record TicketAttachmentVm(
            Long id,
            String fileUrl,
            String fileName,
            LocalDateTime createdAt
    ) {
    }

    public record MailboxVm(
            List<NotificationVm> notifications,
            long unreadCount,
            long totalCount
    ) {
    }

    public record NotificationVm(
            Long id,
            String type,
            String title,
            String body,
            String payloadJson,
            LocalDateTime createdAt,
            Boolean read,
            LocalDateTime readAt
    ) {
    }
}