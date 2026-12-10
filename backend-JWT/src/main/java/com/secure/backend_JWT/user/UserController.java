package com.secure.backend_JWT.user;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserRepository userRepository;

    public UserController(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    // @AuthenticationPrincipal = the UserDetails your JWT filter put in the  SecurityContext
    @GetMapping("/me")
    public UserResponse me(@AuthenticationPrincipal UserDetails principal){
        return userRepository.findByEmail(principal.getUsername())
                .map(UserResponse::from)
                .orElseThrow();
    }
}
