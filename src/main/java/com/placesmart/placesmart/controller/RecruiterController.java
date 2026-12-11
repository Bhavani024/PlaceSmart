package com.placesmart.placesmart.controller;

import com.placesmart.placesmart.dto.JobForm;
import com.placesmart.placesmart.dto.RecruiterCollegesForm;
import com.placesmart.placesmart.model.*;
import com.placesmart.placesmart.repository.*;
import com.placesmart.placesmart.service.FormException;
import com.placesmart.placesmart.service.PlacementService;
import com.placesmart.placesmart.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import com.placesmart.placesmart.service.JobFileService;
import org.springframework.web.multipart.MultipartFile;
import java.security.Principal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/recruiter")
@RequiredArgsConstructor
public class RecruiterController {
    private final UserRepository users;
    private final JobPostRepository jobs;
    private final ApplicationRepository apps;
    private final CollegeRepository colleges;
    private final RecruiterApprovalRepository approvals;
    private final PlacementService placement;
    private final UserService userService;

    private User me(Principal p) { return users.findByEmail(p.getName()).orElseThrow(); }
    private final JobFileService jobFiles;
    @GetMapping("/dashboard")
    public String dashboard(Principal p, Model model) {
        User r = me(p);
        var myJobs = jobs.findByPostedByOrderByCreatedAtDesc(r);
        Map<Long, Long> counts = new LinkedHashMap<>();
        myJobs.forEach(j -> counts.put(j.getId(), apps.countByJob(j)));
        List<RecruiterApproval> myApprovals = approvals.findByRecruiterOrderByRequestedAtDesc(r);
        Set<Long> requested = myApprovals.stream().map(a -> a.getCollege().getId()).collect(Collectors.toSet());

        model.addAttribute("jobs", myJobs);
        model.addAttribute("counts", counts);
        model.addAttribute("recruiter", r);
        model.addAttribute("approvals", myApprovals);
        model.addAttribute("canPost", myApprovals.stream().anyMatch(a -> a.getStatus() == ApprovalStatus.APPROVED));
        model.addAttribute("availableColleges", colleges.findByVerifiedTrueOrderByNameAsc().stream()
                .filter(c -> !requested.contains(c.getId())).toList());
        model.addAttribute("collegesForm", new RecruiterCollegesForm());
        return "recruiter/dashboard";
    }

    @PostMapping("/colleges")
    public String requestColleges(@Valid @ModelAttribute("collegesForm") RecruiterCollegesForm form, BindingResult br,
                                  Principal p, RedirectAttributes ra) {
        if (br.hasErrors()) {
            ra.addFlashAttribute("error", "Select at least one college");
            return "redirect:/recruiter/dashboard";
        }
        int n = userService.requestColleges(me(p), colleges.findAllById(form.getCollegeIds()));
        ra.addFlashAttribute("msg", n + " verification request(s) sent.");
        return "redirect:/recruiter/dashboard";
    }

    private void jobFormModel(Model model) {
        model.addAttribute("action", "/recruiter/jobs");
        model.addAttribute("backUrl", "/recruiter/dashboard");
        model.addAttribute("askCompany", false);
        model.addAttribute("subtitle", "Students of every college that has verified you will see this job.");
    }

    @GetMapping("/jobs/new")
    public String newJob(Principal p, Model model, RedirectAttributes ra) {
        if (!approvals.existsByRecruiterAndStatus(me(p), ApprovalStatus.APPROVED)) {
            ra.addFlashAttribute("error", "You can post jobs once a college has verified your account.");
            return "redirect:/recruiter/dashboard";
        }
        model.addAttribute("form", new JobForm());
        jobFormModel(model);
        return "job-form";
    }
    /** Upload a job description file: fills the form with the description, skills and other details found in it. */
    @PostMapping("/jobs/extract")
    public String extractJob(@RequestParam("file") MultipartFile file, Principal p, Model model, RedirectAttributes ra) {
        if (!approvals.existsByRecruiterAndStatus(me(p), ApprovalStatus.APPROVED)) {
            ra.addFlashAttribute("error", "You can post jobs once a college has verified your account.");
            return "redirect:/recruiter/dashboard";
        }
        JobForm form = new JobForm();
        try {
            form = jobFiles.draft(file);
            model.addAttribute("msg", "Description and skills were read from the file. Please add the other details and post.");
        } catch (FormException e) {
            model.addAttribute("error", e.getMessage());
        }
        model.addAttribute("form", form);
        jobFormModel(model);
        return "job-form";
    }
    @PostMapping("/jobs")
    public String createJob(@Valid @ModelAttribute("form") JobForm form, BindingResult br,
                            Principal p, Model model, RedirectAttributes ra) {
        if (!br.hasErrors()) {
            try {
                placement.createJob(form, me(p));
                ra.addFlashAttribute("msg", "Job posted. It is now visible to students of the colleges that verified you.");
                return "redirect:/recruiter/dashboard";
            } catch (FormException e) {
                FormSupport.attach(br, model, e);
            }
        }
        jobFormModel(model);
        return "job-form";
    }

    @PostMapping("/jobs/{id}/toggle")
    public String toggle(@PathVariable Long id, Principal p, RedirectAttributes ra) {
        JobPost j = jobs.findById(id).orElseThrow();
        boolean reopen = !j.isActive();
        try {
            placement.setActive(id, reopen, me(p));
            ra.addFlashAttribute("msg", reopen ? "Job re-opened" : "Job closed");
        } catch (RuntimeException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/recruiter/dashboard";
    }

    @GetMapping("/jobs/{id}/applicants")
    public String applicants(@PathVariable Long id, Principal p, Model model) {
        JobPost job = jobs.findById(id).orElseThrow();
        if (!job.getPostedBy().getId().equals(me(p).getId())) return "redirect:/recruiter/dashboard";
        model.addAttribute("job", job);
        model.addAttribute("applications", apps.findByJobOrderByMatchScoreDesc(job)); // AI-ranked
        model.addAttribute("statuses", ApplicationStatus.values());
        model.addAttribute("base", "/recruiter");
        model.addAttribute("backUrl", "/recruiter/dashboard");
        return "applicants";
    }

    @PostMapping("/applications/{id}/status")
    public String updateStatus(@PathVariable Long id, @RequestParam ApplicationStatus status,
                               Principal p, RedirectAttributes ra) {
        Long jobId = apps.findById(id).orElseThrow().getJob().getId();
        try {
            placement.updateStatus(id, status, me(p));
            ra.addFlashAttribute("msg", "Status updated to " + status);
        } catch (RuntimeException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/recruiter/jobs/" + jobId + "/applicants";
    }
}
