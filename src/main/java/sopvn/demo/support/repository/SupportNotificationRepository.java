
package sopvn.demo.support.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import sopvn.demo.support.entity.NotificationEntity;

public interface SupportNotificationRepository extends JpaRepository<NotificationEntity, Long> {

	@Query(value = """
			SELECT
			    n.id,
			    n.type,
			    n.title,
			    n.body,
			    n.payload_json,
			    n.created_at
			FROM support.notifications n
			ORDER BY n.created_at DESC
			""", countQuery = """
			SELECT COUNT(*)
			FROM support.notifications
			""", nativeQuery = true)
	Page<NotificationEntity> findAllNotifications(Pageable pageable);
	
	

    @Query(value = """
            SELECT *
            FROM support.notifications
            WHERE 
            title LIKE CONCAT('%',:keyword,'%')
            OR type LIKE CONCAT('%',:keyword,'%')
            ORDER BY created_at DESC
            """,
            countQuery = """
            SELECT COUNT(*)
            FROM support.notifications
            WHERE 
            title LIKE CONCAT('%',:keyword,'%')
            OR type LIKE CONCAT('%',:keyword,'%')
            """,
            nativeQuery = true)
    Page<NotificationEntity> search(
            String keyword,
            Pageable pageable
            );
}
