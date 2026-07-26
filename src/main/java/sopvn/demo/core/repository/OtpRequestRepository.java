package sopvn.demo.core.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import sopvn.demo.core.entity.OtpRequestEntity;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

public interface OtpRequestRepository extends JpaRepository<OtpRequestEntity, UUID> {

    Optional<OtpRequestEntity> findTopByUser_IdAndChannelAndPurposeAndConsumedAtIsNullAndExpiresAtAfterOrderByCreatedAtDesc(
            Long userId,
            String channel,
            String purpose,
            LocalDateTime now
    );

    @Modifying
    @Query("""
            update OtpRequestEntity o
               set o.consumedAt = :now
             where o.user.id = :userId
               and o.channel = :channel
               and o.purpose = :purpose
               and o.consumedAt is null
            """)
    int consumePending(@Param("userId") Long userId,
                       @Param("channel") String channel,
                       @Param("purpose") String purpose,
                       @Param("now") LocalDateTime now);

    @Query("""
            SELECT o
              FROM OtpRequestEntity o
              LEFT JOIN FETCH o.user
             ORDER BY o.createdAt DESC
            """)
    Page<OtpRequestEntity> findAllByOrderByCreatedAtDesc(Pageable pageable);

    @Query("""
            SELECT o
              FROM OtpRequestEntity o
              LEFT JOIN FETCH o.user
             WHERE (:username IS NULL OR :username = '' OR LOWER(o.user.username) LIKE LOWER(CONCAT('%', :username, '%')))
               AND (:channel IS NULL OR :channel = '' OR o.channel = :channel)
             ORDER BY o.createdAt DESC
            """)
    Page<OtpRequestEntity> searchOtpRequests(@Param("username") String username,
                                             @Param("channel") String channel,
                                             Pageable pageable);
}
