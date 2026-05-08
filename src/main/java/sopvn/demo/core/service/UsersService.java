package sopvn.demo.core.service;

import org.springframework.beans.factory.annotation.Autowired;

import sopvn.demo.core.entity.UserEntity;
import sopvn.demo.core.repository.*;

public class UsersService {
@Autowired
	
private UserRepository _userRepository ; 


public UserEntity getUserProfile(String username) {

	// nếu tìm thấy thì trả về entity còn nếu tìm không thấy thì trả lỗi về
	return _userRepository.findByUsername(username).orElseThrow(() -> new RuntimeException("không tìm thấy người dùng")) ; 
	
	
	
} ; 

 
	
	
	
	
	
	
	
	
	
}
