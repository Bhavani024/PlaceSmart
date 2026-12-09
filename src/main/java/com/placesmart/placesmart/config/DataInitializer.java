package com.placesmart.placesmart.config;

import com.placesmart.placesmart.model.Role;
import com.placesmart.placesmart.model.User;
import com.placesmart.placesmart.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class DataInitializer {

    @Bean
    CommandLineRunner seedAdmin(UserRepository users, PasswordEncoder encoder,
                                @Value("${placesmart.admin.email}") String email,
                                @Value("${placesmart.admin.password}") String password) {
        return args -> {
            if (!users.existsByEmail(email)) {
                User admin = new User();
                admin.setName("Placement Officer");
                admin.setEmail(email);
                admin.setPassword(encoder.encode(password));
                admin.setRole(Role.ADMIN);
                users.save(admin);
                System.out.println(">>> Default admin created: " + email + " / " + password);
            }
        };
    }
}