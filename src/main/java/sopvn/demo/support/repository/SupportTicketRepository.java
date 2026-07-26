package sopvn.demo.support.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import sopvn.demo.support.entity.SupportTicketEntity;

@Repository
public interface SupportTicketRepository extends JpaRepository<SupportTicketEntity, Long> {
//    Long countByStatus(String status);
    
    @Query("""
            SELECT t
            FROM SupportTicketEntity t
            JOIN FETCH t.user
            ORDER BY t.createdAt DESC
        """)
        List<SupportTicketEntity> findAllWithUser();

        Long countByStatus(String status);
    
    
    
        @Query("""
                SELECT t
                FROM SupportTicketEntity t
                JOIN FETCH t.user
                WHERE t.id = :id
            """)
            Optional<SupportTicketEntity> findDetailById(@Param("id") Long id);
    
    
        Optional<SupportTicketEntity> findById(Long id);
    
    
    
    
        @Query("""
        		SELECT t
        		FROM SupportTicketEntity t
        		JOIN FETCH t.user u
        		ORDER BY t.createdAt DESC
        		""")
        		Page<SupportTicketEntity> findAllWithUser(Pageable pageable);
    
    
}
