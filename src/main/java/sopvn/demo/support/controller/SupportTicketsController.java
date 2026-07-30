package sopvn.demo.support.controller;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import sopvn.demo.support.entity.SupportTicketEntity;
import sopvn.demo.support.entity.TicketMessageEntity;
import sopvn.demo.support.repository.SupportTicketRepository;
import sopvn.demo.support.repository.TicketMessageRepository;

@Controller
@RequestMapping("/admin")
public class SupportTicketsController {

    private final SupportTicketRepository supportTicketsRepository;
    private final TicketMessageRepository ticketMessageRepository;

    public SupportTicketsController(
            SupportTicketRepository supportTicketsRepository,
            TicketMessageRepository ticketMessageRepository) {
        this.supportTicketsRepository = supportTicketsRepository;
        this.ticketMessageRepository = ticketMessageRepository;
    }

    @GetMapping("/support")
    public String supportHome() {
        return "redirect:/admin/ticket";
    }

    @GetMapping("/ticket")
    public String index(@RequestParam(defaultValue = "0") int page,
    	        @RequestParam(required = false) String username,
    	        @RequestParam(required = false) String category,
    	        @RequestParam(required = false) String status,
    	        @RequestParam(required = false) String priority,
    	        @RequestParam(required = false) String subject,
    		
    		Model model) {
        int safePage = Math.max(page, 0);

        Page<SupportTicketEntity> tickets =
                supportTicketsRepository.search(
                        username,
                        category,
                        status,
                        priority,
                        subject,
                        PageRequest.of(page, 7));
        
        
        
        
//        Page<SupportTicketEntity> tickets = supportTicketsRepository.findAllWithUser(
//                PageRequest.of(safePage, 7));
        model.addAttribute("username", username);
        model.addAttribute("category", category);
        model.addAttribute("status", status);
        model.addAttribute("priority", priority);
        model.addAttribute("subject", subject);
        model.addAttribute("currentPage", safePage);
        model.addAttribute("tickets", tickets);
        model.addAttribute("activeModule", "SUPPORT");
        model.addAttribute("activeTab", "TICKETS");

        return "admin/support/SupportTickets";
    }

//    @GetMapping("/ticket/{id}")
//    public String detail(@PathVariable Long id, Model model) {
//        SupportTicketEntity ticket = supportTicketsRepository.findDetailById(id)
//                .orElseThrow(() -> new IllegalArgumentException("Ticket not found: " + id));
//
//        List<TicketMessageEntity> messages = ticketMessageRepository
//                .findByTicketIdOrderByCreatedAtAsc(id);
//
//        model.addAttribute("ticket", ticket);
//        model.addAttribute("messages", messages);
//        model.addAttribute("activeModule", "SUPPORT");
//        model.addAttribute("activeTab", "TICKETS");
//
//        return "admin/support/SupportTicketDetail";
//    }
    
    
    
    
    
    
    
    
    
    
    
    
    @GetMapping("/ticket/{id}")
    public String detail(
            @PathVariable Long id,
            Model model){

        SupportTicketEntity ticket =
                supportTicketsRepository.findDetailById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException("Ticket not found")
                );


        List<TicketMessageEntity> messages =
                ticketMessageRepository
                .findByTicketIdOrderByCreatedAtAsc(id);


        model.addAttribute("ticket", ticket);

        model.addAttribute("messages", messages);


        model.addAttribute("activeModule","SUPPORT");

        model.addAttribute("activeTab","TICKETS");


        return "admin/support/SupportTicketDetail";
    }
    
    
    
    
    
    
    
    
    @PostMapping("/ticket/{id}/reply")
    @Transactional
    public String reply(
            @PathVariable Long id,
            @RequestParam(name = "message", required = false) String message,
            RedirectAttributes redirectAttributes) {

        String content = message == null ? "" : message.trim();
        if (content.isEmpty()) {
            redirectAttributes.addFlashAttribute(
                    "supportError",
                    "Reply content must not be empty.");
            return "redirect:/admin/ticket/" + id;
        }

        SupportTicketEntity ticket = supportTicketsRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Ticket not found: " + id));

        /*
         * Database constraint CK_support_tickets_status only accepts:
         * OPEN, IN_PROGRESS, RESOLVED.
         * The old code used PROCESSING, which caused SQL Server error 547 and HTTP 500
         * on the first admin reply to an OPEN ticket.
         */
        if ("OPEN".equalsIgnoreCase(ticket.getStatus())) {
            ticket.setStatus("IN_PROGRESS");
            ticket.setClosedAt(null);
            supportTicketsRepository.save(ticket);
        }

        TicketMessageEntity reply = new TicketMessageEntity();
        reply.setTicket(ticket);
        reply.setSenderType("ADMIN");
        reply.setMessage(content);
        reply.setCreatedAt(LocalDateTime.now());
        ticketMessageRepository.save(reply);

        redirectAttributes.addFlashAttribute(
                "supportSuccess",
                "Reply sent successfully.");

        return "redirect:/admin/ticket/" + id;
    }
}
