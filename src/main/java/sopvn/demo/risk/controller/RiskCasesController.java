package sopvn.demo.risk.controller;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import sopvn.demo.core.repository.UserRepository;
import sopvn.demo.risk.repository.RiskCaseRepository;
import sopvn.demo.risk.entity.RiskCaseEntity;

@Controller
@RequestMapping("/admin")
public class RiskCasesController {
private RiskCaseRepository  riskCaseRepository ; 
	
	
	public RiskCasesController(RiskCaseRepository riskCaseRepository) {
		this.riskCaseRepository = riskCaseRepository ; 
	}
	
	
	@GetMapping("/riskCases")
	 public String index(
	            @RequestParam(defaultValue = "0") int page,
	            @RequestParam(required = false) String status,
	            Model model
	    ) {
		
		int pageSize = 7 ; 

	        Page<RiskCaseEntity> cases =
	                riskCaseRepository.search(
	                        status,
	                        PageRequest.of(page,7)
	                );


	        model.addAttribute("cases", cases);
	        model.addAttribute("currentPage", page);
	        model.addAttribute("pageSize", pageSize);

	        model.addAttribute("status", status);


	        model.addAttribute(
	                "totalCases",
	                riskCaseRepository.count()
	        );


	        model.addAttribute(
	                "openCases",
	                riskCaseRepository.countByStatus("OPEN")
	        );


	        model.addAttribute(
	                "processingCases",
	                riskCaseRepository.countByStatus("IN_PROGRESS")
	        );


	        model.addAttribute(
	                "closedCases",
	                riskCaseRepository.countByStatus("CLOSED")
	        );



	        model.addAttribute("activeModule", "AUDIT");
	        model.addAttribute("activeTab", "CASES");


	        return "admin/risk/RiskCases";
	    }
}