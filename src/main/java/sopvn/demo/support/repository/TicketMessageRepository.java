package sopvn.demo.support.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import sopvn.demo.support.entity.TicketMessageEntity;

@Repository
public interface TicketMessageRepository
        extends JpaRepository<TicketMessageEntity, Long>{

    List<TicketMessageEntity>
        findByTicketIdOrderByCreatedAtAsc(Long ticketId);
    
    
    
    
    
    
    
    

}