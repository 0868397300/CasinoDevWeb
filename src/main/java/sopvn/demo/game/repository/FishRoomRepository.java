package sopvn.demo.game.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import sopvn.demo.game.entity.FishRoomEntity;

public interface FishRoomRepository extends JpaRepository<FishRoomEntity, Long>{
//	@Query("SELECT g FROM FishRoomEntity g WHERE g.room.id =: roomId")
//	Page<FishRoomEntity> findByRoomIdPaging(@Param("roomId") long roomId, Pageable pageable);
}
