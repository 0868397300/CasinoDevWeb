package sopvn.demo.promo.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import sopvn.demo.promo.entity.UserVipEntity;

@Repository
public interface UserVipRepository extends JpaRepository<UserVipEntity, Long> {

    /**
     * Admin search user VIP list.
     * JOIN FETCH v.user và v.vipTier — template đọc v.user.username và v.vipTier.name.
     * countQuery riêng (không FETCH) để COUNT chạy nhẹ.
     */
    @Query(value = "SELECT v FROM UserVipEntity v JOIN FETCH v.user u JOIN FETCH v.vipTier t WHERE " +
                   "(:keyword IS NULL OR :keyword = '' OR " +
                   "LOWER(u.username) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
                   "LOWER(u.email) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
                   "AND (:tierId IS NULL OR v.vipTier.id = :tierId)",
           countQuery = "SELECT COUNT(v) FROM UserVipEntity v JOIN v.user u WHERE " +
                        "(:keyword IS NULL OR :keyword = '' OR " +
                        "LOWER(u.username) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
                        "LOWER(u.email) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
                        "AND (:tierId IS NULL OR v.vipTier.id = :tierId)")
    Page<UserVipEntity> searchUserVip(@Param("keyword") String keyword,
                                      @Param("tierId") Long tierId,
                                      Pageable pageable);

    // Đếm user theo từng tier — dùng cho stats card
    @Query("SELECT COUNT(v) FROM UserVipEntity v WHERE v.vipTier.id = :tierId")
    Long countByTierId(@Param("tierId") Long tierId);
}