package sopvn.demo.support.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import sopvn.demo.support.entity.NotificationEntity;

public interface FAQRepository extends JpaRepository<NotificationEntity, Long> {

}
