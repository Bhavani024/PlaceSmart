package com.placesmart.placesmart.controller;

import com.placesmart.placesmart.model.*;
import com.placesmart.placesmart.repository.*;
import com.placesmart.placesmart.service.PlacementService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.util.LinkedHashMap;
import java.util.Map;

@Controller
@RequestMapping("/recruiter")
@RequiredArgsConstructor
public class RecruiterController {
    private final UserRepository users;
    private final JobPostRepository jobs;
    private final ApplicationRepository apps;
    private final PlacementService placement;

    private User me(Principal p) { return users.findByEmail(p.getName()).orElseThrow(); }

    @GetMapping("/dashboard")
    public String dashboard(Principal p, Model model) {
        User r = me(p);
        var myJobs = jobs.findByRecruiterOrderByCreatedAtDesc(r);
        Map<Long, Long> counts = new LinkedHashMap<>();
        myJobs.forEach(j -> counts.put(j.getId(), apps.countByJob(j)));
        model.addAttribute("jobs", myJobs);
        model.addAttribute("counts", counts);
        model.addAttribute("recruiter", r);
        return "recruiter/dashboard";
    }

    @GetMapping("/jobs/new")
    public String newJob(Model model) {
        model.addAttribute("job", new JobPost());
        return "recruiter/job-form";
    }

    @PostMapping("/jobs")
    public String createJob(@ModelAttribute("job") JobPost job, Principal p, RedirectAttributes ra) {
        job.setId(null);
        job.setRecruiter(me(p));
        job.setApproved(false);
        job.setActive(true);
        jobs.save(job);
        ra.addFlashAttribute("msg", "Job submitted. It will be visible to students after admin approval.");
        return "redirect:/recruiter/dashboard";
    }

    @GetMapping("/jobs/{id}/applicants")
    public String applicants(@PathVariable Long id, Principal p, Model model) {
        JobPost job = jobs.findById(id).orElseThrow();
        if (!job.getRecruiter().getId().equals(me(p).getId())) return "redirect:/recruiter/dashboard";
        model.addAttribute("job", job);
        model.addAttribute("applications", apps.findByJobOrderByMatchScoreDesc(job)); // AI-ranked
        model.addAttribute("statuses", ApplicationStatus.values());
        return "recruiter/applicants";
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