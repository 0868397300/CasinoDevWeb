package sopvn.demo.support.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import sopvn.demo.support.entity.SupportTicketEntity;

@Repository
public interface SupportTicketRepository extends JpaRepository<SupportTicketEntity, Long> {
    Long countByStatus(String status);
}
