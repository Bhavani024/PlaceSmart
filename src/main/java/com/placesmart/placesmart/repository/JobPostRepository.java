package com.placesmart.placesmart.repository;

import com.placesmart.placesmart.model.College;
import com.placesmart.placesmart.model.JobPost;
import com.placesmart.placesmart.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface JobPostRepository extends JpaRepository<JobPost, Long> {

    /** Open jobs a student of this college may see: posted by the college admin, or by a recruiter the college approved. */
    @Query("select j from JobPost j where j.active = true and j.deadline >= :today and " +
           "(j.college = :college or exists (select ra.id from RecruiterApproval ra " +
           "where ra.recruiter = j.postedBy and ra.college = :college " +
           "and ra.status = com.placesmart.placesmart.model.ApprovalStatus.APPROVED))")
    List<JobPost> findOpenForCollege(@Param("college") College college, @Param("today") LocalDate today);

    /** Every job (open or not) relevant to a college: own postings plus approved recruiters' postings. */
    @Query("select j from JobPost j where j.college = :college or exists (select ra.id from RecruiterApproval ra " +
           "where ra.recruiter = j.postedBy and ra.college = :college " +
           "and ra.status = com.placesmart.placesmart.model.ApprovalStatus.APPROVED) order by j.createdAt desc")
    List<JobPost> findAllForCollege(@Param("college") College college);

    @Query("select j.requiredSkills from JobPost j where j.requiredSkills is not null")
    List<String> findAllRequiredSkills();

    List<JobPost> findByPostedByOrderByCreatedAtDesc(User postedBy);
    List<JobPost> findByPostedBy(User postedBy);
    List<JobPost> findByCollege(College college);
    List<JobPost> findAllByOrderByCreatedAtDesc();
}
