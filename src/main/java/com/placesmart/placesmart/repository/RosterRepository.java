package com.placesmart.placesmart.repository;

import com.placesmart.placesmart.model.College;
import com.placesmart.placesmart.model.RosterEntry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RosterRepository extends JpaRepository<RosterEntry, Long> {
    List<RosterEntry> findByCollegeOrderByRollNoAsc(College college);
    Optional<RosterEntry> findByCollegeAndRollNo(College college, String rollNo);
    boolean existsByCollegeAndRollNo(College college, String rollNo);
    long countByCollege(College college);
    void deleteByCollege(College college);
}
