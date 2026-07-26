package sopvn.demo.support.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import sopvn.demo.support.entity.NotificationEntity;

public interface DeviceTokensRepository extends JpaRepository<NotificationEntity, Long> {

}
