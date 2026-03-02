package com.betfair.service;

import com.betfair.model.User;
import com.betfair.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    @Autowired
    private UserRepository userRepository;

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        System.out.println("========================================");
        System.out.println("Attempting to load user: " + username);
        System.out.println("========================================");
        
        User user = userRepository.findByUsername(username)
            .orElseThrow(() -> {
                System.out.println("User not found: " + username);
                return new UsernameNotFoundException("User not found: " + username);
            });

        System.out.println("User found: " + user.getUsername());
        System.out.println("User ID: " + user.getId());
        System.out.println("Encoded password: " + user.getPassword());
        System.out.println("========================================");

        return org.springframework.security.core.userdetails.User.builder()
            .username(user.getUsername())
            .password(user.getPassword())
            .build();
    }
}