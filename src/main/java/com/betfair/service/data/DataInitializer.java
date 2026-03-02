package com.betfair.service.data;

import com.betfair.model.User;
import com.betfair.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class DataInitializer implements CommandLineRunner {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) throws Exception {
        // Create or update default admin user
        Optional<User> existingUser = userRepository.findByUsername("admin");
        
        if (existingUser.isEmpty()) {
            // Create new user
            User defaultUser = new User();
            defaultUser.setUsername("admin");
            String encodedPassword = passwordEncoder.encode("password");
            defaultUser.setPassword(encodedPassword);
            defaultUser.setName("Administrator");
            User savedUser = userRepository.save(defaultUser);
            
            System.out.println("========================================");
            System.out.println("Default user created successfully!");
            System.out.println("Username: admin");
            System.out.println("Password: password");
            System.out.println("Encoded password: " + encodedPassword);
            System.out.println("User ID: " + savedUser.getId());
            System.out.println("========================================");
        } else {
            // Update existing user's password
            User user = existingUser.get();
            String encodedPassword = passwordEncoder.encode("password");
            user.setPassword(encodedPassword);
            userRepository.save(user);
            
            System.out.println("========================================");
            System.out.println("Existing user password updated!");
            System.out.println("Username: admin");
            System.out.println("Password: password");
            System.out.println("Encoded password: " + encodedPassword);
            System.out.println("User ID: " + user.getId());
            System.out.println("========================================");
        }
    }
}