package com.placesmart.placesmart.controller;

import com.placesmart.placesmart.model.StudentProfile;
import com.placesmart.placesmart.repository.ApplicationRepository;
import com.placesmart.placesmart.repository.StudentProfileRepository;
import com.placesmart.placesmart.service.JobMatch;
import com.placesmart.placesmart.service.PlacementService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.util.List;

@Controller
@RequestMapping("/student")
@RequiredArgsConstructor
public class StudentController {
    private final StudentProfileRepository profiles;
    private final ApplicationRepository apps;
    private final PlacementService placement;

    private StudentProfile me(Principal p) {
        return profiles.findByUserEmail(p.getName()).orElseThrow();
    }

    @GetMapping("/dashboard")
    public String dashboard(Principal p, Model model) {
        StudentProfile s = me(p);
        List<JobMatch> all = placement.recommend(s);
        model.addAttribute("profile", s);
        model.addAttribute("top", all.stream().filter(JobMatch::isEligible).limit(3).toList());
        model.addAttribute("applications", apps.findByStudentOrderByAppliedAtDesc(s).size());
        model.addAttribute("openJobs", all.size());
        boolean incomplete = s.getCgpa() == null || s.getSkills() == null || s.getSkills().isBlank();
        model.addAttribute("incomplete", incomplete);
        return "student/dashboard";
    }

    @GetMapping("/profile")
    public String profile(Principal p, Model model) {
        model.addAttribute("profile", me(p));
        return "student/profile";
    }

    @PostMapping("/profile")
    public String saveProfile(@ModelAttribute StudentProfile form, Principal p, RedirectAttributes ra) {
        StudentProfile s = me(p);
        s.setRollNo(form.getRollNo());
        s.setBranch(form.getBranch());
        s.setPhone(form.getPhone());
        s.setCgpa(form.getCgpa());
        s.setGraduationYear(form.getGraduationYear());
        s.setSkills(form.getSkills());
        s.setResumeSummary(form.getResumeSummary());
        profiles.save(s);
        ra.addFlashAttribute("msg", "Profile updated. Your AI match scores have been refreshed.");
        return "redirect:/student/profile";
    }

    @GetMapping("/jobs")
    public String jobs(Principal p, Model model) {
        model.addAttribute("matches", placement.recommend(me(p)));
        return "student/jobs";
    }

    @PostMapping("/jobs/{id}/apply")
    public String apply(@PathVariable Long id, Principal p, RedirectAttributes ra) {
        try {
            placement.apply(me(p), id);
            ra.addFlashAttribute("msg", "Application submitted!");
        } catch (RuntimeException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/student/jobs";
    }

    @GetMapping("/applications")
    public String applications(Principal p, Model model) {
        model.addAttribute("applications", apps.findByStudentOrderByAppliedAtDesc(me(p)));
        return "student/applications";
    }
}