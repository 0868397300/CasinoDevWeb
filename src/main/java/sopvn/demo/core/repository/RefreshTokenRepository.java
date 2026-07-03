package sopvn.demo.core.repository;

import java.time.LocalDateTime;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import sopvn.demo.core.entity.RefreshTokenEntity;

public interface RefreshTokenRepository extends JpaRepository<RefreshTokenEntity, UUID> {

    @Modifying
    @Query("""
            update RefreshTokenEntity r
            set r.revokedAt = :now
            where r.user.id = :userId
              and r.revokedAt is null
            """)
    void revokeAll(Long userId, LocalDateTime now);
}