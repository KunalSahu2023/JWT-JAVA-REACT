package com.secure.backend_JWT.admin;

import com.secure.backend_JWT.user.UserRepository;
import com.secure.backend_JWT.user.UserResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")// second layer, on top of the URL role in SecurityConfig
public class AdminController {
    private final UserRepository userRepository;
    public AdminController(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @GetMapping("/users")
    public List<UserResponse> allUsers(){
        return userRepository.findAll().stream().map(UserResponse::from).toList();
    }
}
