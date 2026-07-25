package sopvn.demo.core.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import sopvn.demo.core.entity.UserCredentialsEntity;

import java.util.Optional;

@Repository
public interface UserCredentialsRepository extends JpaRepository<UserCredentialsEntity, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT credentials
            FROM UserCredentialsEntity credentials
            WHERE credentials.userId = :userId
            """)
    Optional<UserCredentialsEntity> findByIdForUpdate(@Param("userId") Long userId);
}
