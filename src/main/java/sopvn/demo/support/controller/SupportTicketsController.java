package sopvn.demo.support.controller;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import sopvn.demo.core.repository.RoleRepository;
import sopvn.demo.core.repository.UserRepository;
import sopvn.demo.support.entity.SupportTicketEntity;
import sopvn.demo.support.entity.TicketMessageEntity;
import sopvn.demo.support.repository.SupportTicketRepository;
import sopvn.demo.support.repository.TicketMessageRepository;

@Controller
@RequestMapping("/admin")
public class SupportTicketsController {

	private SupportTicketRepository supportTicketsRepository;
	private TicketMessageRepository ticketMessageRepository ; 

	public SupportTicketsController(SupportTicketRepository supportTicketsRepository, TicketMessageRepository ticketMessageRepository) {
		this.supportTicketsRepository = supportTicketsRepository;
		this.ticketMessageRepository = ticketMessageRepository ; 
	}
	@GetMapping("/ticket")

	public String index(@RequestParam(defaultValue = "0") int page, Model model) {

		
		
		
		
		
		
		Page<SupportTicketEntity> tickets =
	            supportTicketsRepository.findAllWithUser(
	                    PageRequest.of(page, 7));
		
		model.addAttribute("currentPage", page);
	    model.addAttribute("tickets", tickets);

		    model.addAttribute("activeModule", "SUPPORT");
		    model.addAttribute("activeTab", "TICKETS");
		return "admin/support/SupportTickets";

	}
	
	@GetMapping("/ticket/{id}")
	public String detail(@PathVariable Long id, Model model) {
		List<TicketMessageEntity> messages =
		        ticketMessageRepository
		            .findByTicketIdOrderByCreatedAtAsc(id);

		model.addAttribute("messages",messages);
	    SupportTicketEntity ticket = supportTicketsRepository
	            .findDetailById(id)
	            .orElseThrow(() -> new RuntimeException("Ticket not found"));

	    model.addAttribute("ticket", ticket);

	    model.addAttribute("activeModule", "SUPPORT");
	    model.addAttribute("activeTab", "TICKETS");

	    return "admin/support/SupportTicketDetail";
	}
	
	
	@PostMapping("/ticket/{id}/reply")
	public String reply(@PathVariable Long id,
	                    @RequestParam("message") String message) {

	    SupportTicketEntity ticket = supportTicketsRepository
	            .findById(id)
	            .orElseThrow(() -> new RuntimeException("Ticket not found"));

	    TicketMessageEntity reply = new TicketMessageEntity();
	    if (message == null || message.trim().isEmpty()) {
	        return "redirect:/admin/ticket/" + id;
	    }
	    reply.setTicket(ticket);
	    reply.setSenderType("ADMIN");
	    reply.setMessage(message);
	    reply.setCreatedAt(LocalDateTime.now());
	    if ("OPEN".equals(ticket.getStatus())) {

	        ticket.setStatus("PROCESSING");

	        supportTicketsRepository.save(ticket);
	    }
	    ticketMessageRepository.save(reply);

	    return "redirect:/admin/ticket/" + id;
	}
}
