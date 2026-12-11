package com.placesmart.placesmart.repository;

import com.placesmart.placesmart.model.College;
import com.placesmart.placesmart.model.StudentProfile;
import com.placesmart.placesmart.model.User;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StudentProfileRepository extends JpaRepository<StudentProfile, Long> {
    Optional<StudentProfile> findByUserEmail(String email);
    Optional<StudentProfile> findByUser(User user);
    List<StudentProfile> findByCollege(College college, Sort sort);
    List<StudentProfile> findByCollege(College college);
    long countByPlacedTrue();
    long countByCollege(College college);
    long countByCollegeAndPlacedTrue(College college);
}
