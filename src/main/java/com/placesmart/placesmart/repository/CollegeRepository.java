package com.placesmart.placesmart.repository;

import com.placesmart.placesmart.model.College;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CollegeRepository extends JpaRepository<College, Long> {
    boolean existsByNameIgnoreCase(String name);
    boolean existsByContactEmailIgnoreCase(String email);
    List<College> findByVerifiedTrueOrderByNameAsc();
    List<College> findAllByOrderByNameAsc();
    long countByVerifiedFalseAndRejectedFalse();
}
