package com.placesmart.placesmart.service;

import com.placesmart.placesmart.dto.RegisterForm;
import com.placesmart.placesmart.model.Role;
import com.placesmart.placesmart.model.StudentProfile;
import com.placesmart.placesmart.model.User;
import com.placesmart.placesmart.repository.StudentProfileRepository;
import com.placesmart.placesmart.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserService {
    private final UserRepository users;
    private final StudentProfileRepository profiles;
    private final PasswordEncoder encoder;

    @Transactional
    public void register(RegisterForm f) {
        if (f.getRole() == Role.ADMIN || f.getRole() == null)
            throw new IllegalArgumentException("Invalid role selected");
        if (users.existsByEmail(f.getEmail()))
            throw new IllegalArgumentException("Email already registered");
        if (f.getRole() == Role.RECRUITER && (f.getCompanyName() == null || f.getCompanyName().isBlank()))
            throw new IllegalArgumentException("Company name is required for recruiters");

        User u = new User();
        u.setName(f.getName());
        u.setEmail(f.getEmail().toLowerCase());
        u.setPassword(encoder.encode(f.getPassword()));
        u.setRole(f.getRole());
        u.setCompanyName(f.getRole() == Role.RECRUITER ? f.getCompanyName() : null);
        users.save(u);

        if (f.getRole() == Role.STUDENT) {
            StudentProfile p = new StudentProfile();
            p.setUser(u);
            profiles.save(p);
        }
    }
}