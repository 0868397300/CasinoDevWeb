package sopvn.demo.support.repository;


import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import sopvn.demo.support.entity.TicketAttachmentEntity;


public interface TicketAttachmentRepository 
extends JpaRepository<TicketAttachmentEntity, Long>{


    List<TicketAttachmentEntity>
    findByTicketId(Long ticketId);


}