package com.placesmart.placesmart.repository;

import com.placesmart.placesmart.model.ApprovalStatus;
import com.placesmart.placesmart.model.College;
import com.placesmart.placesmart.model.RecruiterApproval;
import com.placesmart.placesmart.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RecruiterApprovalRepository extends JpaRepository<RecruiterApproval, Long> {
    List<RecruiterApproval> findByRecruiterOrderByRequestedAtDesc(User recruiter);
    List<RecruiterApproval> findByCollegeOrderByRequestedAtDesc(College college);
    Optional<RecruiterApproval> findByRecruiterAndCollege(User recruiter, College college);
    boolean existsByRecruiterAndStatus(User recruiter, ApprovalStatus status);
    boolean existsByRecruiterAndCollegeAndStatus(User recruiter, College college, ApprovalStatus status);
    long countByCollegeAndStatus(College college, ApprovalStatus status);
    void deleteByRecruiter(User recruiter);
    void deleteByCollege(College college);
}
