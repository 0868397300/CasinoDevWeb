package sopvn.demo.support.repository;


import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import sopvn.demo.support.entity.NotificationReceiptEntity;


public interface NotificationReceiptRepository 
extends JpaRepository<NotificationReceiptEntity,
NotificationReceiptEntity.NotificationReceiptId>{



    @EntityGraph(attributePaths = "user")
    Page<NotificationReceiptEntity>
    findByNotificationId(
            Long notificationId,
            Pageable pageable
    );



    @Query("""
    SELECT COUNT(r)
    FROM NotificationReceiptEntity r
    WHERE r.notification.id=:id
    """)
    Long countTotal(Long id);



    @Query("""
    SELECT COUNT(r)
    FROM NotificationReceiptEntity r
    WHERE r.notification.id=:id
    AND r.isRead=true
    """)
    Long countRead(Long id);



    @Query("""
    SELECT COUNT(r)
    FROM NotificationReceiptEntity r
    WHERE r.notification.id=:id
    AND r.isRead=false
    """)
    Long countUnread(Long id);

}
