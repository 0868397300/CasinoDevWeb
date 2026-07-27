package sopvn.demo.support.repository;

import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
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
    
    
        @EntityGraph(attributePaths = {"user"})
        @Query("""
            SELECT t
            FROM SupportTicketEntity t
            JOIN t.user u
            WHERE
                (:username IS NULL OR :username = '' OR LOWER(u.username) LIKE LOWER(CONCAT('%', :username, '%')))
            AND (:category IS NULL OR :category = '' OR t.category = :category)
            AND (:status IS NULL OR :status = '' OR t.status = :status)
            AND (:priority IS NULL OR :priority = '' OR t.priority = :priority)
            AND (:subject IS NULL OR :subject = '' OR LOWER(t.subject) LIKE LOWER(CONCAT('%', :subject, '%')))
            ORDER BY t.createdAt DESC
        """)
        Page<SupportTicketEntity> search(
                @Param("username") String username,
                @Param("category") String category,
                @Param("status") String status,
                @Param("priority") String priority,
                @Param("subject") String subject,
                Pageable pageable);
        
        
        
        
        
        
        
        
}
