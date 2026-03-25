package sopvn.demo.payment.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import sopvn.demo.payment.entity.WithdrawChannelEntity;

import java.util.Optional;

@Repository
public interface WithdrawChannelRepository extends JpaRepository<WithdrawChannelEntity, Long> {
    Optional<WithdrawChannelEntity> findByCodeAndIsActiveTrue(String code);
}
