package sopvn.demo.core.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import sopvn.demo.core.entity.OtpRequestEntity;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

public interface OtpRequestRepository extends JpaRepository<OtpRequestEntity, UUID> {

    Optional<OtpRequestEntity> findTopByUser_IdAndChannelAndConsumedAtIsNullAndExpiresAtAfterOrderByCreatedAtDesc(
            Long userId,
            String channel,
            LocalDateTime now
    );

    @Modifying
    @Query("""
            update OtpRequestEntity o
            set o.consumedAt = :now
            where o.user.id = :userId
              and o.channel = :channel
              and o.consumedAt is null
            """)
    int consumePending(Long userId, String channel, LocalDateTime now);
}