package sopvn.demo.support.controller;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import sopvn.demo.support.repository.DeviceTokensRepository;
import sopvn.demo.support.repository.FAQRepository;
import sopvn.demo.support.entity.FaqEntity;

@Controller
@RequestMapping("/admin")
public class FAQController {

	private FAQRepository FAQRepsitory;

	public FAQController(FAQRepository FAQRepsitory) {
		this.FAQRepsitory = FAQRepsitory;

	}

	@GetMapping("/faq")
	public String index(

			@RequestParam(defaultValue = "") String keyword, @RequestParam(defaultValue = "") String category,
			@RequestParam(required = false) Boolean active, @RequestParam(defaultValue = "0") int page,

			Model model) {

		int pageSize = 7;

		Page<FaqEntity> faqs = FAQRepsitory.search(category, keyword, active, PageRequest.of(page, pageSize));

		model.addAttribute("faqs", faqs);
		model.addAttribute("pageSize", pageSize);

		model.addAttribute("keyword", keyword);
		model.addAttribute("category", category);
		model.addAttribute("active", active);

		model.addAttribute("activeModule", "SUPPORT");
		model.addAttribute("activeTab", "FAQ");

		return "admin/support/FAQ";
	}

	@PostMapping("/faq/add")
	public String add(FaqEntity faq,
	                  @RequestParam(defaultValue="false")
	                  Boolean isActive,
	                  RedirectAttributes ra){

	    faq.setIsActive(isActive);

	    if(faq.getDisplayOrder()==null){

	        faq.setDisplayOrder(0);

	    }
	
	    ra.addFlashAttribute(
	            "success",
	            "FAQ updated successfully.");
	    FAQRepsitory.save(faq);

	    return "redirect:/admin/faq";

	}

	@PostMapping("/faq/edit")
	public String edit(FaqEntity faq,
			RedirectAttributes ra) {
		FaqEntity entity = FAQRepsitory.findById(faq.getId()).orElseThrow();

		entity.setCategory(faq.getCategory());
		entity.setQuestion(faq.getQuestion());
		entity.setAnswer(faq.getAnswer());
		if(faq.getDisplayOrder()==null){

		    entity.setDisplayOrder(0);

		}else{

		    entity.setDisplayOrder(faq.getDisplayOrder());

		}		entity.setIsActive(faq.getIsActive());
		ra.addFlashAttribute(
		        "success",
		        "FAQ updated successfully.");
		FAQRepsitory.save(entity);		return "redirect:/admin/faq";
	}

	@PostMapping("/faq/delete/{id}")
	public String delete(@PathVariable Long id, RedirectAttributes ra) {
		ra.addFlashAttribute(
		        "success",
		        "FAQ deleted successfully.");
		FAQRepsitory.findById(id)
		.ifPresent(FAQRepsitory::delete);
		return "redirect:/admin/faq";
	}
	
	
	@PostMapping("/faq/toggle/{id}")
	public String toggle(@PathVariable Long id, RedirectAttributes ra) {
		ra.addFlashAttribute(
		        "success",
		        "FAQ status updated.");
	    FaqEntity faq = FAQRepsitory.findById(id).orElseThrow();

	    faq.setIsActive(!faq.getIsActive());

	    FAQRepsitory.save(faq);

	    return "redirect:/admin/faq";
	}
	
	
	
	
	
	
	
	
	
	
	
	
	
	

}
