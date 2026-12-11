package com.placesmart.placesmart.service;

import com.placesmart.placesmart.model.Role;
import com.placesmart.placesmart.model.User;
import com.placesmart.placesmart.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {
    private final UserRepository users;

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        User u = users.findByEmailIgnoreCase(email.trim())
                .orElseThrow(() -> new UsernameNotFoundException("No user: " + email));

        // College admins and students cannot sign in while their college is not verified.
        boolean collegeBlocked = (u.getRole() == Role.COLLEGE_ADMIN || u.getRole() == Role.STUDENT)
                && (u.getCollege() == null || !u.getCollege().isVerified());

        return org.springframework.security.core.userdetails.User.withUsername(u.getEmail())
                .password(u.getPassword())
                .roles(u.getRole().name())
                .disabled(!u.isEnabled() || collegeBlocked)
                .build();
    }
}
