package sopvn.demo.support.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import sopvn.demo.support.entity.DeviceTokenEntity;
import sopvn.demo.support.entity.NotificationEntity;

public interface DeviceTokensRepository extends JpaRepository<DeviceTokenEntity, Long> {
	  @Query("""
	            SELECT d
	            FROM DeviceTokenEntity d
	            JOIN FETCH d.user
	            ORDER BY d.createdAt DESC
	            """)
	    Page<DeviceTokenEntity> findAllWithUser(Pageable pageable);
}
