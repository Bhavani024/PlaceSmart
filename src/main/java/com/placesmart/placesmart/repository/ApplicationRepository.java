package com.placesmart.placesmart.repository;

import com.placesmart.placesmart.model.Application;
import com.placesmart.placesmart.model.ApplicationStatus;
import com.placesmart.placesmart.model.JobPost;
import com.placesmart.placesmart.model.StudentProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ApplicationRepository extends JpaRepository<Application, Long> {
    List<Application> findByStudentOrderByAppliedAtDesc(StudentProfile student);
    List<Application> findByJobOrderByMatchScoreDesc(JobPost job);
    List<Application> findByStudentAndStatus(StudentProfile student, ApplicationStatus status);
    List<Application> findByJob(JobPost job);
    boolean existsByStudentAndJob(StudentProfile student, JobPost job);
    long countByJob(JobPost job);
    long countByStudent(StudentProfile student);
    void deleteByStudent(StudentProfile student);
    void deleteByJob(JobPost job);
}
