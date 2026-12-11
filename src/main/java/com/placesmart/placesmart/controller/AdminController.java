package com.placesmart.placesmart.controller;

import com.placesmart.placesmart.dto.CollegeApplicationForm;
import com.placesmart.placesmart.dto.StudentSignupForm;
import com.placesmart.placesmart.model.*;
import com.placesmart.placesmart.repository.*;
import com.placesmart.placesmart.service.EmailService;
import com.placesmart.placesmart.service.FormException;
import com.placesmart.placesmart.service.PlacementService;
import com.placesmart.placesmart.service.ResumeService;
import com.placesmart.placesmart.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Whole-application administrator: full control over colleges, students, recruiters and jobs. */
@Controller
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminController {
    private final UserRepository users;
    private final StudentProfileRepository students;
    private final CollegeRepository colleges;
    private final RosterRepository roster;
    private final JobPostRepository jobs;
    private final ApplicationRepository apps;
    private final UserService userService;
    private final PlacementService placement;
    private final ResumeService resumes;
    private final EmailService email;

    private static ResponseStatusException notFound() { return new ResponseStatusException(HttpStatus.NOT_FOUND); }

    // ------------------------------------------------------------------ dashboard

    @GetMapping("/dashboard")
    public String dashboard(Model model) {
        long totalStudents = students.count();
        long placed = students.countByPlacedTrue();
        model.addAttribute("colleges", colleges.count());
        model.addAttribute("pendingColleges", colleges.countByVerifiedFalseAndRejectedFalse());
        model.addAttribute("totalStudents", totalStudents);
        model.addAttribute("placed", placed);
        model.addAttribute("placementRate", totalStudents == 0 ? 0 : Math.round(placed * 100.0 / totalStudents));
        model.addAttribute("recruiters", users.countByRole(Role.RECRUITER));
        model.addAttribute("totalJobs", jobs.count());
        model.addAttribute("totalApplications", apps.count());
        return "admin/dashboard";
    }

    // ------------------------------------------------------------------ colleges

       @GetMapping("/colleges")
    public String collegeList(@RequestParam(required = false) String status, Model model) {
        List<College> list = colleges.findAllByOrderByNameAsc();
        if ("pending".equals(status)) {
            list = list.stream().filter(c -> !c.isVerified() && !c.isRejected()).toList();
        }
        Map<Long, Long> studentCounts = new HashMap<>();
        Map<Long, Long> rosterCounts = new HashMap<>();
        list.forEach(c -> {
            studentCounts.put(c.getId(), students.countByCollege(c));
            rosterCounts.put(c.getId(), roster.countByCollege(c));
        });
        model.addAttribute("colleges", list);
        model.addAttribute("studentCounts", studentCounts);
        model.addAttribute("rosterCounts", rosterCounts);
        model.addAttribute("status", status);
        return "admin/colleges";
    }

    @GetMapping("/colleges/new")
    public String newCollege(Model model) {
        model.addAttribute("form", new CollegeApplicationForm());
        return "admin/college-form";
    }

    /** Adds a college directly: it is accepted immediately and its admin login is emailed. */
    @PostMapping("/colleges")
    public String addCollege(@Valid @ModelAttribute("form") CollegeApplicationForm form, BindingResult br,
                             Model model, RedirectAttributes ra) {
        if (!br.hasErrors()) {
            try {
                College c = userService.applyCollege(form);
                ra.addFlashAttribute("msg", acceptAndNotify(c));
                return "redirect:/admin/colleges";
            } catch (FormException e) {
                FormSupport.attach(br, model, e);
            }
        }
        return "admin/college-form";
    }

    @PostMapping("/colleges/{id}/accept")
    public String accept(@PathVariable Long id, RedirectAttributes ra) {
        College c = colleges.findById(id).orElseThrow(AdminController::notFound);
        try {
            ra.addFlashAttribute("msg", acceptAndNotify(c));
        } catch (FormException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/colleges";
    }

    @PostMapping("/colleges/{id}/reject")
    public String reject(@PathVariable Long id, RedirectAttributes ra) {
        College c = colleges.findById(id).orElseThrow(AdminController::notFound);
        if (c.getAdmin() != null) {
            ra.addFlashAttribute("error", "This college already has an admin. Suspend or remove it instead.");
        } else {
            c.setRejected(true);
            c.setVerified(false);
            colleges.save(c);
            ra.addFlashAttribute("msg", "Application from " + c.getName() + " rejected");
        }
        return "redirect:/admin/colleges";
    }

    @PostMapping("/colleges/{id}/suspend")
    public String suspend(@PathVariable Long id, RedirectAttributes ra) {
        College c = colleges.findById(id).orElseThrow(AdminController::notFound);
        c.setVerified(false);
        colleges.save(c);
        ra.addFlashAttribute("msg", c.getName() + " suspended - its admin and students cannot log in");
        return "redirect:/admin/colleges";
    }

    /** Accepts the college and emails the admin's login; if email is not set up, the details are shown here instead. */
    private String acceptAndNotify(College c) {
        UserService.AcceptResult r = userService.acceptCollege(c);
        if (r.tempPassword() == null) return c.getName() + " is active again.";
        boolean sent = email.sendCollegeAccepted(r.adminEmail(), r.adminName(), c.getName(), r.tempPassword());
        if (sent) return c.getName() + " accepted. Login details were emailed to " + r.adminEmail() + ".";
        return c.getName() + " accepted, but email is not configured (or failed). Send these details to the college - "
                + "login: " + r.adminEmail() + " / temporary password: " + r.tempPassword();
    }

    @PostMapping("/colleges/{id}/delete")
    public String deleteCollege(@PathVariable Long id, RedirectAttributes ra) {
        College c = colleges.findById(id).orElseThrow(AdminController::notFound);
        String name = c.getName();
        userService.removeCollege(c);
        ra.addFlashAttribute("msg", "Removed " + name + " with its admin, students and jobs");
        return "redirect:/admin/colleges";
    }

    // ------------------------------------------------------------------ students

    @GetMapping("/students")
    public String studentList(@RequestParam(required = false) Long collegeId,
                              @RequestParam(defaultValue = "all") String filter,
                              @RequestParam(required = false) String q, Model model) {
        List<StudentProfile> list = students.findAll(Sort.by("college.name", "user.name"));
        if (collegeId != null) list = list.stream().filter(s -> s.getCollege().getId().equals(collegeId)).toList();
        if ("placed".equals(filter)) list = list.stream().filter(StudentProfile::isPlaced).toList();
        if (q != null && !q.isBlank()) {
            String needle = q.trim().toLowerCase(Locale.ROOT);
            list = list.stream().filter(s -> s.getUser().getName().toLowerCase(Locale.ROOT).contains(needle)
                    || s.getRollNo().toLowerCase(Locale.ROOT).contains(needle)
                    || s.getUser().getEmail().contains(needle)).toList();
        }
        model.addAttribute("students", list);
        model.addAttribute("colleges", colleges.findAllByOrderByNameAsc());
        model.addAttribute("collegeId", collegeId);
        model.addAttribute("filter", "placed".equals(filter) ? "placed" : "all");
        model.addAttribute("q", q == null ? "" : q);
        return "admin/students";
    }

    @GetMapping("/students/new")
    public String newStudent(@RequestParam(required = false) Long collegeId, Model model) {
        StudentSignupForm f = new StudentSignupForm();
        f.setCollegeId(collegeId);
        model.addAttribute("form", f);
        model.addAttribute("colleges", colleges.findByVerifiedTrueOrderByNameAsc());
        return "admin/student-form";
    }

    @PostMapping("/students")
    public String addStudent(@Valid @ModelAttribute("form") StudentSignupForm form, BindingResult br,
                             Model model, RedirectAttributes ra) {
        FormSupport.passwordsMatch(br, form.getPassword(), form.getConfirmPassword(), "confirmPassword");
        if (!br.hasErrors()) {
            try {
                userService.registerStudent(form, true);
                ra.addFlashAttribute("msg", "Student account created");
                return "redirect:/admin/students";
            } catch (FormException e) {
                FormSupport.attach(br, model, e);
            }
        }
        model.addAttribute("colleges", colleges.findByVerifiedTrueOrderByNameAsc());
        return "admin/student-form";
    }

    @GetMapping("/students/{id}")
    public String student(@PathVariable Long id, Model model) {
        StudentProfile s = students.findById(id).orElseThrow(AdminController::notFound);
        model.addAttribute("s", s);
        model.addAttribute("applications", apps.findByStudentOrderByAppliedAtDesc(s));
        model.addAttribute("base", "/admin");
        return "student-detail";
    }

    @GetMapping("/students/{id}/resume")
    public ResponseEntity<byte[]> resume(@PathVariable Long id) {
        StudentProfile s = students.findById(id).orElseThrow(AdminController::notFound);
        return resumes.download(s.getResumeStoredName(), s.getResumeFileName());
    }

    @PostMapping("/students/{id}/toggle")
    public String toggleStudent(@PathVariable Long id, @RequestParam(required = false) String back, RedirectAttributes ra) {
        StudentProfile s = students.findById(id).orElseThrow(AdminController::notFound);
        User u = s.getUser();
        u.setEnabled(!u.isEnabled());
        users.save(u);
        ra.addFlashAttribute("msg", u.getName() + (u.isEnabled() ? " enabled" : " disabled"));
        return "detail".equals(back) ? "redirect:/admin/students/" + id : "redirect:/admin/students";
    }

    @PostMapping("/students/{id}/delete")
    public String deleteStudent(@PathVariable Long id, RedirectAttributes ra) {
        StudentProfile s = students.findById(id).orElseThrow(AdminController::notFound);
        String name = s.getUser().getName();
        userService.removeStudent(s);
        ra.addFlashAttribute("msg", "Removed student " + name);
        return "redirect:/admin/students";
    }

    // ------------------------------------------------------------------ college admins and recruiters

        @GetMapping("/users")
    public String userList(@RequestParam(required = false) String role, Model model) {
        List<Role> roles = "RECRUITER".equals(role)
                ? List.of(Role.RECRUITER)
                : List.of(Role.COLLEGE_ADMIN, Role.RECRUITER);
        model.addAttribute("users", users.findByRoleIn(roles, Sort.by("role", "name")));
        model.addAttribute("role", role);
        return "admin/users";
    }

        @GetMapping("/applications")
    public String applications(Model model) {
        model.addAttribute("applications", apps.findAll(Sort.by(Sort.Direction.DESC, "appliedAt")));
        return "admin/applications";
    }
    
    @PostMapping("/users/{id}/toggle")
    public String toggle(@PathVariable Long id, RedirectAttributes ra) {
        User u = users.findById(id).orElseThrow(AdminController::notFound);
        if (u.getRole() == Role.ADMIN) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        u.setEnabled(!u.isEnabled());
        users.save(u);
        ra.addFlashAttribute("msg", u.getName() + (u.isEnabled() ? " enabled" : " disabled"));
        return "redirect:/admin/users";
    }

    /** Only recruiters can be removed here; a college admin goes away together with the college. */
    @PostMapping("/users/{id}/delete")
    public String deleteUser(@PathVariable Long id, RedirectAttributes ra) {
        User u = users.findById(id).orElseThrow(AdminController::notFound);
        if (u.getRole() != Role.RECRUITER) {
            ra.addFlashAttribute("error", "Only recruiters can be removed here. Remove the college to remove its admin.");
            return "redirect:/admin/users";
        }
        userService.removeRecruiter(u);
        ra.addFlashAttribute("msg", "Recruiter removed");
        return "redirect:/admin/users";
    }

    // ------------------------------------------------------------------ jobs

    @GetMapping("/jobs")
    public String jobList(Model model) {
        List<JobPost> list = jobs.findAllByOrderByCreatedAtDesc();
        Map<Long, Long> counts = new HashMap<>();
        list.forEach(j -> counts.put(j.getId(), apps.countByJob(j)));
        model.addAttribute("jobs", list);
        model.addAttribute("counts", counts);
        return "admin/jobs";
    }

    @PostMapping("/jobs/{id}/toggle")
    public String toggleJob(@PathVariable Long id, Principal me, RedirectAttributes ra) {
        JobPost j = jobs.findById(id).orElseThrow(AdminController::notFound);
        boolean reopen = !j.isActive();
        User admin = users.findByEmail(me.getName()).orElseThrow();
        placement.setActive(id, reopen, admin);
        ra.addFlashAttribute("msg", (reopen ? "Re-opened: " : "Closed: ") + j.getTitle());
        return "redirect:/admin/jobs";
    }

    @PostMapping("/jobs/{id}/delete")
    public String deleteJob(@PathVariable Long id, RedirectAttributes ra) {
        JobPost j = jobs.findById(id).orElseThrow(AdminController::notFound);
        String title = j.getTitle();
        placement.deleteJob(j);
        ra.addFlashAttribute("msg", "Deleted job: " + title);
        return "redirect:/admin/jobs";
    }
}
