package com.secure.backend_JWT.config;

import com.secure.backend_JWT.user.Role;
import com.secure.backend_JWT.user.User;
import com.secure.backend_JWT.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

// H2 is in memory, so we create demo users on every start, Dev only
@Component
public class DataSeeder implements CommandLineRunner {
    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public DataSeeder(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }


    @Override
    public void run(String... args) throws Exception {
        createIfMissing("Admin", "admin@secureauth.dev", "Admin@123", Role.ADMIN);
        createIfMissing("Demo User", "user@secureauth.dev", "User@1234", Role.USER);
    }

    private void createIfMissing(String name, String email, String rawPassword, Role role){
        if (!userRepository.existsByEmail(email)){
            userRepository.save(new User(name, email, passwordEncoder.encode(rawPassword), role));
            log.info("Seeded {} user: {}", role, email);
        }
    }
}
