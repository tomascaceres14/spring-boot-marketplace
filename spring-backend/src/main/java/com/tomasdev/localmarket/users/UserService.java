package com.tomasdev.localmarket.users;

import com.tomasdev.localmarket.auth.dto.PasswordChangeDTO;
import com.tomasdev.localmarket.auth.dto.UserRegisterDTO;
import org.springframework.data.domain.Page;

public interface UserService {

    User register(UserRegisterDTO req);
    User findByEmail(String email);
    User findById(String id);
    Page<User> findAll(Integer page, Integer size);
    Integer updateStatusById(String id, Integer status);
    Integer updateRoleById(String id, String role);
    void changePassword(PasswordChangeDTO passwordDTO, String jwt);
}
