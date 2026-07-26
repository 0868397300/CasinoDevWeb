package sopvn.demo.core.controller;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import sopvn.demo.core.entity.RoleEntity;
import sopvn.demo.core.entity.SecurityEventEntity;
import sopvn.demo.core.repository.RoleRepository;
import sopvn.demo.core.repository.SecurityEventRepository;
import sopvn.demo.core.repository.UserRepository;

	@Controller
	@RequestMapping("/admin")
	
	
	
	public class EventSecurityController {
		
		private SecurityEventRepository   securityEventRepository ; 
		
		public EventSecurityController(SecurityEventRepository  securityEventRepository) {
			 this.securityEventRepository = securityEventRepository; 
		}
		
		
		
		
		
		
		
		
	
		
	
		
		
		
		@GetMapping("/event")
		public String index(
	            @RequestParam(defaultValue = "0") int page,
	            @RequestParam(required=false) String username,
	            @RequestParam(required=false) String type,
	            @RequestParam(required = false) String keyword,

				Model model) {
		

//			 int size = 7;
//
//
//		        Page<SecurityEventEntity> events =
//		                securityEventRepository
//		                .findAllWithUser(
//		                        PageRequest.of(page, size)
//		                );
		        
		        
		        
		        
			 PageRequest pageable = PageRequest.of(page, 7);

			    Page<SecurityEventEntity> events =
			            securityEventRepository.searchEvents(
			                    keyword,
			                    type,
			                    pageable);
		        
		        
		        
		        Map<Long, String> loginStatus = new HashMap<>();

		        for(SecurityEventEntity event : events){

		            String status = "Normal";


		            if("LOGIN_SUCCESS".equals(event.getType())){


		                List<SecurityEventEntity> previous =
		                    securityEventRepository.findPreviousLogin(
		                        event.getUser().getId(),
		                        event.getCreatedAt(),
		                        PageRequest.of(0,1)
		                    );


		                if(!previous.isEmpty()){

		                    SecurityEventEntity old = previous.get(0);


		                    String oldBrowser = getBrowser(old.getUserAgent());

		                    String currentBrowser = getBrowser(event.getUserAgent());


		                    if(!oldBrowser.equals(currentBrowser)){
		                        status = "Suspicious";
		                    }

		                }

		            }


		            loginStatus.put(event.getId(), status);

		        }


		        model.addAttribute("loginStatus", loginStatus);
			
	        model.addAttribute("events", events);
	        model.addAttribute("keyword", keyword);
	        model.addAttribute("type", type);
			
			model.addAttribute("activeModule", "USERS");
	        model.addAttribute("activeTab", "EVENT");
			return "admin/core/Event" ; 
		}
		
		
		
		
		
		private String getBrowser(String ua){

		    if(ua == null)
		        return "Unknown";


		    if(ua.contains("Edg"))
		        return "Edge";

		    if(ua.contains("Chrome"))
		        return "Chrome";

		    if(ua.contains("Firefox"))
		        return "Firefox";

		    if(ua.contains("Safari"))
		        return "Safari";


		    return "Unknown";
		}
}
	
