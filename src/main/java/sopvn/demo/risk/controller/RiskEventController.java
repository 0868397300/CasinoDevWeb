package sopvn.demo.risk.controller;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import sopvn.demo.core.repository.UserRepository;
import sopvn.demo.risk.entity.RiskEventEntity;
import sopvn.demo.risk.repository.RiskEventRepository;
import sopvn.demo.risk.repository.RiskRuleRepository;

@Controller
@RequestMapping("/admin")
public class RiskEventController {
	private RiskEventRepository riskEventRepository ; 
	private RiskRuleRepository riskRuleRepository ; 
	private UserRepository userRepository ; 

	
	public RiskEventController( RiskEventRepository riskEventRepository,RiskRuleRepository riskRuleRepository,UserRepository  userRepository ) {
		this.riskEventRepository = riskEventRepository ; 
		this.riskRuleRepository = riskRuleRepository ; 
		this.userRepository = userRepository ; 

	}

	@GetMapping("/risk")
	public String riskHome() {
		return "redirect:/admin/riskEvent";
	}
	
	
	@GetMapping("/riskEvent")
	public String index(

	        @RequestParam(defaultValue = "0") int page,

	        @RequestParam(defaultValue = "desc") String sort,

	        @RequestParam(required = false) String username,
	        @RequestParam(required = false) Long rule,

	        @RequestParam(required = false) String severity,

	        @RequestParam(required = false) String status,

	        Model model) {

	    Sort sorting;

	    if (sort.equals("asc")) {

	        sorting = Sort.by("createdAt").ascending();

	    } else {

	        sorting = Sort.by("createdAt").descending();

	    }

	    PageRequest pageable =
	            PageRequest.of(page,7,sorting);

	    Page<RiskEventEntity> events =
	            riskEventRepository.search(
	                    username,
	                    rule,
	                    severity,
	                    status,
	                    pageable);

	    model.addAttribute("events",events);

	    model.addAttribute("allUsers",
	            userRepository.findAll());

	    model.addAttribute("allRules",
	            riskRuleRepository.findAll());

	    model.addAttribute("currentPage",page);

	    model.addAttribute("pageSize",7);

	    model.addAttribute("sort",sort);

	    model.addAttribute("activeModule","AUDIT");

	    model.addAttribute("activeTab","EVENT");

	    return "admin/risk/RiskEvent";
	}
}
