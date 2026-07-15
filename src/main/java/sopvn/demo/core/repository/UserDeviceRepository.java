package sopvn.demo.core.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import sopvn.demo.core.entity.UserDeviceEntity;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserDeviceRepository extends JpaRepository<UserDeviceEntity, UUID> {

    List<UserDeviceEntity> findByUserIdOrderByLastSeenAtDesc(Long userId);

    Optional<UserDeviceEntity> findByUserIdAndDeviceFingerprint(Long userId, String deviceFingerprint);

    Optional<UserDeviceEntity> findByIdAndUserId(UUID id, Long userId);

    long countByUserId(Long userId);

    long countByUserIdAndPlatform(Long userId, String platform);

    List<UserDeviceEntity> findByUserId(Long userId);
    
    
    
    
    @Query("""
            select count(rt)
            from RefreshTokenEntity rt
            where rt.user.id = :userId
              and rt.device.id = :deviceId
              and rt.revokedAt is null
              and rt.expiresAt > CURRENT_TIMESTAMP
            """)	
    long countActiveTokens(Long userId, UUID deviceId);

    @Modifying
    @Query("""
            update RefreshTokenEntity rt
            set rt.revokedAt = CURRENT_TIMESTAMP
            where rt.user.id = :userId
              and rt.device.id in :deviceIds
              and rt.revokedAt is null
            """)
    int revokeTokensByDeviceIds(Long userId, List<UUID> deviceIds);

    @Modifying
    @Query("""
            update RefreshTokenEntity rt
            set rt.revokedAt = CURRENT_TIMESTAMP
            where rt.user.id = :userId
              and rt.revokedAt is null
            """)
    int revokeAllTokensByUserId(Long userId);
}