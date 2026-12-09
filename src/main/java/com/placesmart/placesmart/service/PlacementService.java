package com.placesmart.placesmart.service;

import com.placesmart.placesmart.model.*;
import com.placesmart.placesmart.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PlacementService {
    private final JobPostRepository jobs;
    private final ApplicationRepository apps;
    private final StudentProfileRepository students;
    private final MatchingService matcher;

    /** Open, approved jobs ranked by AI match score for this student. */
    public List<JobMatch> recommend(StudentProfile s) {
        Set<Long> applied = apps.findByStudentOrderByAppliedAtDesc(s).stream()
                .map(a -> a.getJob().getId()).collect(Collectors.toSet());
        return jobs.findByApprovedTrueAndActiveTrueAndDeadlineGreaterThanEqual(LocalDate.now()).stream()
                .map(j -> new JobMatch(j, matcher.score(s, j), matcher.eligible(s, j),
                        applied.contains(j.getId()), matcher.missingSkills(s, j)))
                .sorted(Comparator.comparingInt(JobMatch::getScore).reversed())
                .toList();
    }

    @Transactional
    public void apply(StudentProfile s, Long jobId) {
        JobPost j = jobs.findById(jobId).orElseThrow(() -> new IllegalArgumentException("Job not found"));
        if (!j.isApproved() || !j.isActive() || (j.getDeadline() != null && j.getDeadline().isBefore(LocalDate.now())))
            throw new IllegalStateException("This job is not open for applications");
        if (!matcher.eligible(s, j))
            throw new IllegalStateException("You do not meet the eligibility criteria (CGPA / branch)");
        if (apps.existsByStudentAndJob(s, j))
            throw new IllegalStateException("You have already applied");
        Application a = new Application();
        a.setStudent(s);
        a.setJob(j);
        a.setMatchScore(matcher.score(s, j));
        apps.save(a);
    }

    @Transactional
    public void updateStatus(Long appId, ApplicationStatus status, User recruiter) {
        Application a = apps.findById(appId).orElseThrow(() -> new IllegalArgumentException("Application not found"));
        if (!a.getJob().getRecruiter().getId().equals(recruiter.getId()))
            throw new SecurityException("Not your job posting");
        a.setStatus(status);
        if (status == ApplicationStatus.SELECTED) {
            StudentProfile sp = a.getStudent();
            sp.setPlaced(true);
            students.save(sp);
        }
        apps.save(a);
    }
}