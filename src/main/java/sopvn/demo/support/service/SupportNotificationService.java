package sopvn.demo.support.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import sopvn.demo.game.entity.GameEntity;
import sopvn.demo.game.repository.GameAdminRepository;
import sopvn.demo.support.entity.NotificationEntity;
import sopvn.demo.support.repository.SupportNotificationRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
public class SupportNotificationService {

    @PersistenceContext(unitName = "core")
    private EntityManager em;

    @Transactional
    public void notifyAdmins(String type, String title, String body, String payloadJson) {
        Set<Long> adminUserIds = new LinkedHashSet<>(findAdminUserIds());
        if (adminUserIds.isEmpty()) {
            return;
        }
        Long notificationId = insertNotification(type, title, body, payloadJson);
        for (Long userId : adminUserIds) {
            insertReceiptIfMissing(notificationId, userId);
        }
    }

    @Transactional
    public void notifyUser(Long userId, String type, String title, String body, String payloadJson) {
        if (userId == null) {
            return;
        }
        Long notificationId = insertNotification(type, title, body, payloadJson);
        insertReceiptIfMissing(notificationId, userId);
    }

    @Transactional(readOnly = true)
    public List<Long> findAdminUserIds() {
        @SuppressWarnings("unchecked")
        List<Number> rows = em.createNativeQuery("""
                SELECT DISTINCT ur.user_id
                FROM core.user_roles ur
                JOIN core.roles r ON r.id = ur.role_id
                WHERE UPPER(r.code) NOT IN (N'PLAYER', N'CMS_ADMIN', N'MARKETING_ADMIN')
                """).getResultList();
        return rows.stream().map(Number::longValue).toList();
    }

    private Long insertNotification(String type, String title, String body, String payloadJson) {
        Object idObj = em.createNativeQuery("""
                INSERT INTO support.notifications(type, title, body, payload_json, created_at)
                OUTPUT INSERTED.id
                VALUES(?, ?, ?, ?, ?)
                """)
                .setParameter(1, safe(type, 50))
                .setParameter(2, safe(title, 200))
                .setParameter(3, body == null ? "" : body.trim())
                .setParameter(4, payloadJson)
                .setParameter(5, LocalDateTime.now())
                .getSingleResult();
        return ((Number) idObj).longValue();
    }

    private void insertReceiptIfMissing(Long notificationId, Long userId) {
        if (notificationId == null || userId == null || receiptExists(notificationId, userId)) {
            return;
        }
        em.createNativeQuery("""
                INSERT INTO support.notification_receipts(notification_id, user_id, is_read, read_at)
                VALUES(?, ?, 0, NULL)
                """)
                .setParameter(1, notificationId)
                .setParameter(2, userId)
                .executeUpdate();
    }

    private boolean receiptExists(Long notificationId, Long userId) {
        Object value = em.createNativeQuery("""
                SELECT COUNT(1)
                FROM support.notification_receipts
                WHERE notification_id = ? AND user_id = ?
                """)
                .setParameter(1, notificationId)
                .setParameter(2, userId)
                .getSingleResult();
        return value != null && ((Number) value).longValue() > 0L;
    }

    private String safe(String value, int max) {
        String normalized = value == null ? "" : value.trim();
        return normalized.length() <= max ? normalized : normalized.substring(0, max);
    }
	@Autowired
	private SupportNotificationRepository snR;

    public Page<NotificationEntity> getPaging(int page, int size) {
		try {
			if (page < 0) {
				page = 0;
			} else if (size <= 0) {
				size = 10;
			}
			return snR.findAllNotifications(PageRequest.of(page, size));
		} catch (Exception e) {
			e.printStackTrace();
			return Page.empty();
		}
	}
}
