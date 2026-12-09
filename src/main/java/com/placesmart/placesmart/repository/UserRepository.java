package com.placesmart.placesmart.repository;

import com.placesmart.placesmart.model.Role;
import com.placesmart.placesmart.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);
    boolean existsByEmail(String email);
    long countByRole(Role role);
    List<User> findByRoleNot(Role role);
}