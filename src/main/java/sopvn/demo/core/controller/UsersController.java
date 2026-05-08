package sopvn.demo.core.controller;

import java.util.List;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

import sopvn.demo.core.entity.UserEntity;
import sopvn.demo.core.repository.*;

@Controller
@RequestMapping("/admin")
public class UsersController {

	private final UserRepository userRepository ; 
	
	
//	@GetMapping("/users")
//    public String index() {
//        return "admin/users/IndexUsers";
//    }
	
	
	
	public UsersController(UserRepository userRepository) {
		this.userRepository = userRepository ; 
	} ; 
	
	
	
	@GetMapping("/users")
	public String index(Model model) {
		List<UserEntity> users = userRepository.findAll(); 
		model.addAttribute("users", users) ; 
		return "admin/users/IndexUsers" ; 
	}
	
	
	
	@GetMapping("/users/{uname}")
	public String getUserDetail(@PathVariable("uname") String username, Model model) {
		System.out.println("Đã nhận được yêu cầu xem chi tiết cho user: " + username);
	    // Dùng hàm findByUsername mà bạn đã tạo ở đầu câu chuyện
	    UserEntity user = userRepository.findByUsername(username)
	            .orElseThrow(() -> new RuntimeException("User không tồn tại!"));
	    
	    model.addAttribute("userData", user);
	    return "admin/users/UserDetails";
	}
	
	
	
	
	
	
//	
//	@GetMapping("details")
//	public String index() {
//		List<UserEntity> users = userRepository.findByUsername(username) ;
//		model.addAtribute("users", user) ; 
//		return "admin/users/UserDetails" ; 
//	}
}
