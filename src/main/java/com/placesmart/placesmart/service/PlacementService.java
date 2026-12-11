package com.placesmart.placesmart.service;

import com.placesmart.placesmart.dto.JobForm;
import com.placesmart.placesmart.model.*;
import com.placesmart.placesmart.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PlacementService {
    private final JobPostRepository jobs;
    private final ApplicationRepository apps;
    private final StudentProfileRepository students;
    private final RecruiterApprovalRepository approvals;
    private final MatchingService matcher;

    // ------------------------------------------------------------------ student side

    /** Open jobs visible to the student's college, ranked by match score. */
    public List<JobMatch> recommend(StudentProfile s) {
        Set<Long> applied = apps.findByStudentOrderByAppliedAtDesc(s).stream()
                .map(a -> a.getJob().getId()).collect(Collectors.toSet());
        return jobs.findOpenForCollege(s.getCollege(), LocalDate.now()).stream()
                .map(j -> toMatch(s, j, applied.contains(j.getId())))
                .sorted(Comparator.comparingInt(JobMatch::getScore).reversed())
                .toList();
    }

    /** One job as this student sees it (full details + eligibility). Throws NoSuchElementException if not visible. */
    public JobMatch matchFor(StudentProfile s, Long jobId) {
        JobPost j = jobs.findById(jobId).orElseThrow(() -> new NoSuchElementException("Job not found"));
        if (!isVisibleTo(j, s.getCollege())) throw new NoSuchElementException("Job not found");
        return toMatch(s, j, apps.existsByStudentAndJob(s, j));
    }

    private JobMatch toMatch(StudentProfile s, JobPost j, boolean applied) {
        return new JobMatch(j, matcher.score(s, j), matcher.eligible(s, j), applied,
                matcher.missingSkills(s, j), matcher.blockers(s, j), isOpen(j));
    }

    @Transactional
    public void apply(StudentProfile s, Long jobId) {
        JobPost j = jobs.findById(jobId).orElseThrow(() -> new IllegalArgumentException("Job not found"));
        if (!isVisibleTo(j, s.getCollege())) throw new IllegalArgumentException("Job not found");
        if (!isOpen(j)) throw new IllegalStateException("This job is not open for applications");
        List<String> blockers = matcher.blockers(s, j);
        if (!blockers.isEmpty()) throw new IllegalStateException(String.join(" ", blockers));
        if (apps.existsByStudentAndJob(s, j)) throw new IllegalStateException("You have already applied");
        Application a = new Application();
        a.setStudent(s);
        a.setJob(j);
        a.setMatchScore(matcher.score(s, j));
        apps.save(a);
    }

    // ------------------------------------------------------------------ job visibility

    public static boolean isOpen(JobPost j) {
        return j.isActive() && (j.getDeadline() == null || !j.getDeadline().isBefore(LocalDate.now()));
    }

    /** College-posted jobs belong to that college only; recruiter jobs are visible to colleges that approved the recruiter. */
    public boolean isVisibleTo(JobPost j, College college) {
        if (college == null) return false;
        if (j.getCollege() != null) return j.getCollege().getId().equals(college.getId());
        return approvals.existsByRecruiterAndCollegeAndStatus(j.getPostedBy(), college, ApprovalStatus.APPROVED);
    }

    // ------------------------------------------------------------------ posting jobs

    @Transactional
    public JobPost createJob(JobForm f, User poster) {
        JobPost j = new JobPost();
        j.setPostedBy(poster);
        if (poster.getRole() == Role.RECRUITER) {
            if (!approvals.existsByRecruiterAndStatus(poster, ApprovalStatus.APPROVED))
                throw new FormException(null, "You can post jobs only after at least one college has verified your account.");
            j.setCompanyName(poster.getCompanyName());
        } else if (poster.getRole() == Role.COLLEGE_ADMIN) {
            if (f.getCompanyName() == null || f.getCompanyName().isBlank())
                throw new FormException("companyName", "Company name is required");
            j.setCompanyName(f.getCompanyName().trim());
            j.setCollege(poster.getCollege());
        } else {
            throw new FormException(null, "This account cannot post jobs");
        }
        j.setTitle(f.getTitle().trim());
        j.setLocation(f.getLocation().trim());
        j.setDescription(f.getDescription().trim());
        j.setRequiredSkills(String.join(", ", MatchingService.parseList(f.getRequiredSkills())));
        j.setMinCgpa(f.getMinCgpa() == null ? 0.0 : f.getMinCgpa());
        j.setMaxBacklogs(f.getMaxBacklogs());
        j.setAllowedBranches(String.join(", ", MatchingService.parseList(f.getAllowedBranches())));
        j.setSalaryLpa(f.getSalaryLpa());
        j.setDeadline(f.getDeadline());
        j.setActive(true);
        return jobs.save(j);
    }

    @Transactional
    public void setActive(Long jobId, boolean active, User actor) {
        JobPost j = jobs.findById(jobId).orElseThrow(() -> new NoSuchElementException("Job not found"));
        requireOwnerOrAdmin(j, actor);
        j.setActive(active);
        jobs.save(j);
    }

    /** Deletes a job with its applications and re-computes placement of anyone who had been selected for it. */
    @Transactional
    public void deleteJob(JobPost j) {
        Set<StudentProfile> affected = new HashSet<>();
        for (Application a : apps.findByJob(j)) {
            if (a.getStatus() == ApplicationStatus.SELECTED) affected.add(a.getStudent());
        }
        apps.deleteByJob(j);
        jobs.delete(j);
        jobs.flush();
        affected.forEach(this::refreshPlacement);
    }

    // ------------------------------------------------------------------ applicants

    @Transactional
    public void updateStatus(Long appId, ApplicationStatus status, User actor) {
        Application a = apps.findById(appId).orElseThrow(() -> new IllegalArgumentException("Application not found"));
        requireOwnerOrAdmin(a.getJob(), actor);
        a.setStatus(status);
        apps.saveAndFlush(a);
        refreshPlacement(a.getStudent());
    }

    /** placed = has at least one SELECTED application; placedSalary = best package among them. */
    @Transactional
    public void refreshPlacement(StudentProfile s) {
        List<Application> selected = apps.findByStudentAndStatus(s, ApplicationStatus.SELECTED);
        double best = selected.stream()
                .mapToDouble(a -> a.getJob().getSalaryLpa() == null ? 0 : a.getJob().getSalaryLpa())
                .max().orElse(0);
        s.setPlaced(!selected.isEmpty());
        s.setPlacedSalaryLpa(selected.isEmpty() ? null : best);
        students.save(s);
    }

    private static void requireOwnerOrAdmin(JobPost j, User actor) {
        boolean admin = actor.getRole() == Role.ADMIN;
        boolean owner = j.getPostedBy() != null && j.getPostedBy().getId().equals(actor.getId());
        if (!admin && !owner) throw new SecurityException("You can only manage jobs that you posted");
    }
}
