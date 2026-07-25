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

    Optional<OtpRequestEntity>
    findTopByUser_IdAndChannelAndPurposeAndConsumedAtIsNullAndExpiresAtAfterOrderByCreatedAtDesc(
            Long userId,
            String channel,
            String purpose,
            LocalDateTime now
    );

    Optional<OtpRequestEntity>
    findByIdAndUser_IdAndChannelAndPurposeAndConsumedAtIsNullAndExpiresAtAfter(
            UUID id,
            Long userId,
            String channel,
            String purpose,
            LocalDateTime now
    );

    @Modifying
    @Query("""
            UPDATE OtpRequestEntity otp
               SET otp.consumedAt = :now
             WHERE otp.user.id = :userId
               AND otp.channel = :channel
               AND otp.purpose = :purpose
               AND otp.consumedAt IS NULL
            """)
    int consumePending(
            @Param("userId") Long userId,
            @Param("channel") String channel,
            @Param("purpose") String purpose,
            @Param("now") LocalDateTime now
    );

    @Query("""
            SELECT otp
            FROM OtpRequestEntity otp
            LEFT JOIN FETCH otp.user
            ORDER BY otp.createdAt DESC
            """)
    Page<OtpRequestEntity> findAllByOrderByCreatedAtDesc(Pageable pageable);

    @Query("""
            SELECT otp
            FROM OtpRequestEntity otp
            LEFT JOIN FETCH otp.user
            WHERE (:username IS NULL OR :username = ''
                   OR LOWER(otp.user.username) LIKE LOWER(CONCAT('%', :username, '%')))
              AND (:channel IS NULL OR :channel = '' OR otp.channel = :channel)
            ORDER BY otp.createdAt DESC
            """)
    Page<OtpRequestEntity> searchOtpRequests(
            @Param("username") String username,
            @Param("channel") String channel,
            Pageable pageable
    );
}
