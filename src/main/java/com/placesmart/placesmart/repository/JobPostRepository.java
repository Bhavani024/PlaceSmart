package com.placesmart.placesmart.repository;

import com.placesmart.placesmart.model.JobPost;
import com.placesmart.placesmart.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface JobPostRepository extends JpaRepository<JobPost, Long> {
    List<JobPost> findByApprovedTrueAndActiveTrueAndDeadlineGreaterThanEqual(LocalDate today);
    List<JobPost> findByRecruiterOrderByCreatedAtDesc(User recruiter);
    List<JobPost> findAllByOrderByCreatedAtDesc();
    long countByApprovedFalseAndActiveTrue();
}