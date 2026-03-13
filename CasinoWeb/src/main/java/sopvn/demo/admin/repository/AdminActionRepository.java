package sopvn.demo.admin.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import sopvn.demo.admin.entity.AdminActionEntity;

@Repository
public interface AdminActionRepository extends JpaRepository<AdminActionEntity, Long> {
    // Có thể thêm method tìm kiếm log theo adminId hoặc targetId nếu cần
    // Ví dụ: Tìm xem admin này đã làm gì
    // Page<AdminActionEntity> findByAdminUserIdOrderByCreatedAtDesc(Long adminUserId, Pageable pageable);
}