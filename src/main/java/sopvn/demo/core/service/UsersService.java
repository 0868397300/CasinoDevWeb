package sopvn.demo.core.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import jakarta.transaction.Transactional;
import sopvn.demo.core.entity.RoleEntity;
import sopvn.demo.core.entity.UserEntity;
import sopvn.demo.core.repository.*;
@Service
public class UsersService {
@Autowired
	
private UserRepository _userRepository ; 


@Autowired
private RoleRepository _roleRepository;

public UserEntity getUserProfile(String username) {

	// nếu tìm thấy thì trả về entity còn nếu tìm không thấy thì trả lỗi về
	return _userRepository.findByUsername(username).orElseThrow(() -> new RuntimeException("không tìm thấy người dùng")) ; 
	
	
	
} ; 

 
	
@Transactional
public void unlinkBank(String username) {

    UserEntity user = _userRepository.findByUsername(username)
            .orElseThrow(() -> new RuntimeException("User not found"));

    user.setBankAccountName(null);
    user.setBankCode(null);
    user.setBankName(null);
    user.setBankAccountNo(null);
    user.setBankLinkedAt(null);
    user.setBankAccountNameLockedAt(null);

    _userRepository.save(user);
}
	
	
@Transactional
public void changeRole(String username, Long roleId) {

    UserEntity user = _userRepository.findByUsername(username)
            .orElseThrow(() -> new RuntimeException("User not found"));

    RoleEntity role = _roleRepository.findById(roleId)
            .orElseThrow(() -> new RuntimeException("Role not found"));

    // Xóa role cũ
    user.getRoles().clear();

    // Thêm role mới
    user.getRoles().add(role);

    _userRepository.save(user);
}
	
	
}
