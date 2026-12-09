package com.placesmart.placesmart.controller;

import com.placesmart.placesmart.model.JobPost;
import com.placesmart.placesmart.model.Role;
import com.placesmart.placesmart.model.User;
import com.placesmart.placesmart.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminController {
    private final UserRepository users;
    private final StudentProfileRepository students;
    private final JobPostRepository jobs;
    private final ApplicationRepository apps;

    @GetMapping("/dashboard")
    public String dashboard(Model model) {
        long totalStudents = users.countByRole(Role.STUDENT);
        long placed = students.countByPlacedTrue();
        model.addAttribute("totalStudents", totalStudents);
        model.addAttribute("placed", placed);
        model.addAttribute("placementRate", totalStudents == 0 ? 0 : Math.round(placed * 100.0 / totalStudents));
        model.addAttribute("recruiters", users.countByRole(Role.RECRUITER));
        model.addAttribute("totalJobs", jobs.count());
        model.addAttribute("pendingJobs", jobs.countByApprovedFalseAndActiveTrue());
        model.addAttribute("totalApplications", apps.count());
        return "admin/dashboard";
    }

    @GetMapping("/jobs")
    public String jobList(Model model) {
        model.addAttribute("jobs", jobs.findAllByOrderByCreatedAtDesc());
        return "admin/jobs";
    }

    @PostMapping("/jobs/{id}/approve")
    public String approve(@PathVariable Long id, RedirectAttributes ra) {
        JobPost j = jobs.findById(id).orElseThrow();
        j.setApproved(true);
        j.setActive(true);
        jobs.save(j);
        ra.addFlashAttribute("msg", "Job approved: " + j.getTitle());
        return "redirect:/admin/jobs";
    }

    @PostMapping("/jobs/{id}/reject")
    public String reject(@PathVariable Long id, RedirectAttributes ra) {
        JobPost j = jobs.findById(id).orElseThrow();
        j.setApproved(false);
        j.setActive(false);
        jobs.save(j);
        ra.addFlashAttribute("msg", "Job rejected / deactivated: " + j.getTitle());
        return "redirect:/admin/jobs";
    }

    @GetMapping("/users")
    public String userList(Model model) {
        model.addAttribute("users", users.findByRoleNot(Role.ADMIN));
        return "admin/users";
    }

    @PostMapping("/users/{id}/toggle")
    public String toggle(@PathVariable Long id, RedirectAttributes ra) {
        User u = users.findById(id).orElseThrow();
        u.setEnabled(!u.isEnabled());
        users.save(u);
        ra.addFlashAttribute("msg", u.getName() + (u.isEnabled() ? " enabled" : " disabled"));
        return "redirect:/admin/users";
    }
}