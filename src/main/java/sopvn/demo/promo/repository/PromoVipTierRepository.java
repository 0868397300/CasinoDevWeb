package sopvn.demo.promo.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import sopvn.demo.promo.entity.VipTierEntity;

import java.util.List;

/**
 * FIX: Đổi tên từ VipTierRepository → PromoVipTierRepository
 * để tránh BeanDefinitionOverrideException với sopvn.demo.client.service.VipTierRepository.
 * Spring lấy bean name từ class name (lowercase first char) — trùng tên class = conflict.
 */
@Repository
public interface PromoVipTierRepository extends JpaRepository<VipTierEntity, Long> {
    List<VipTierEntity> findAllByOrderByMinPointsAsc();
}