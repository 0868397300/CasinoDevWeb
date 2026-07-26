	package sopvn.demo.risk.controller;
	
	import org.springframework.data.domain.Page;
	import org.springframework.data.domain.PageRequest;
	import org.springframework.stereotype.Controller;
	import org.springframework.ui.Model;
	import org.springframework.web.bind.annotation.GetMapping;
	import org.springframework.web.bind.annotation.PostMapping;
	import org.springframework.web.bind.annotation.RequestMapping;
	import org.springframework.web.bind.annotation.RequestParam;
	
	import sopvn.demo.core.repository.UserRepository;
	import sopvn.demo.risk.repository.RiskRuleRepository;
	import sopvn.demo.risk.entity.RiskRuleEntity;
	
	@Controller
	@RequestMapping("/admin")
	
	public class RiskRuleController {
		private RiskRuleRepository riskRuleRepository;
	
		public RiskRuleController(RiskRuleRepository riskRuleRepository) {
			this.riskRuleRepository = riskRuleRepository;
		}
	
		@GetMapping("riskRule")
		public String index(@RequestParam(defaultValue = "0") int page,
	
				@RequestParam(required = false) String code,
	
				@RequestParam(required = false) String name,
	
				@RequestParam(required = false) Boolean active, Model model) {
	
			  PageRequest pageable = PageRequest.of(page, 7);
	
			    Page<RiskRuleEntity> rules =
			            riskRuleRepository.search(code, name, active, pageable);
			    
			    
			model.addAttribute("rules", rules);
			model.addAttribute("currentPage", page);
			model.addAttribute("pageSize", 7);
			model.addAttribute("activeModule", "AUDIT");
			model.addAttribute("activeTab", "RULE");
			return "admin/risk/RiskRule";
		}
		
		@PostMapping("/riskRule/create")
		public String create(RiskRuleEntity rule) {
		    System.out.println("=== CREATE RISK RULE ===");

		    rule.setParamsJson("{}");

		    riskRuleRepository.save(rule);
	
		    return "redirect:/admin/riskRule";
		}
		
		@PostMapping("/riskRule/edit")
		public String edit(RiskRuleEntity rule) {

		    RiskRuleEntity oldRule =
		            riskRuleRepository.findById(rule.getId()).orElseThrow();

		    oldRule.setCode(rule.getCode());
		    oldRule.setName(rule.getName());
		    oldRule.setIsActive(rule.getIsActive());

		    riskRuleRepository.save(oldRule);

		    return "redirect:/admin/riskRule";
		}
		
	}
