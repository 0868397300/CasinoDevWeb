package sopvn.demo.core.controller;


import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import sopvn.demo.core.entity.RoleEntity;
import sopvn.demo.core.repository.*; 


@Controller
@RequestMapping("/admin")
public class RoleController {
	
	
	private UserRepository userRepository ; 
	private RoleRepository roleRepository ; 
	
	public RoleController(UserRepository userRepository, RoleRepository roleRepository) {
		 this.userRepository = userRepository; 
		 this.roleRepository = roleRepository ;
	}
	

	
	
	
	@GetMapping("role")
	public String index(
	        @RequestParam(defaultValue = "0") int page,
	        @RequestParam(defaultValue = "asc") String sort,
			Model model) {
		Sort sorting;

		if(sort.equals("desc")) {
		    sorting = Sort.by("name").descending();
		} else {
		    sorting = Sort.by("name").ascending();
		}

		PageRequest pageable =
		        PageRequest.of(page, 8, sorting);
		Page<RoleEntity> roles = roleRepository.findAll(pageable);
		
		
	    
	    
	    
	    
	    
	    model.addAttribute("sort", sort);
		model.addAttribute("roles", roles) ; 
		model.addAttribute("currentPage", page) ; 
		model.addAttribute("pageSize", 8) ; 
        model.addAttribute("activeModule", "USERS");
        model.addAttribute("activeTab", "ROLE");
		return "admin/role/RoleIndex" ; 
	}
	
	@PostMapping("/role/update")
	public String update(
	        @RequestParam Long id,
	        @RequestParam String name,
	        @RequestParam String code
	        ) {

	    RoleEntity role = roleRepository.findById(id).orElseThrow();

	    role.setName(name);
	    role.setCode(code);

	    roleRepository.save(role);

	    return "redirect:/admin/role";
	}
	
	@PostMapping("/role/add")
	public String addRole(
	        @RequestParam String name,
	        @RequestParam String code) {

	    RoleEntity role = new RoleEntity();

	    role.setName(name);
	    role.setCode(code);

	    roleRepository.save(role);

	    return "redirect:/admin/role";
	}
}
