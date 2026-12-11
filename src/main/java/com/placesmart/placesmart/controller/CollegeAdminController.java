package com.placesmart.placesmart.controller;

import com.placesmart.placesmart.dto.JobForm;
import com.placesmart.placesmart.dto.PasswordChangeForm;
import com.placesmart.placesmart.dto.RosterForm;
import com.placesmart.placesmart.model.*;
import com.placesmart.placesmart.repository.*;
import com.placesmart.placesmart.service.FormException;
import com.placesmart.placesmart.service.JobFileService;
import com.placesmart.placesmart.service.PlacementService;
import com.placesmart.placesmart.service.ResumeService;
import com.placesmart.placesmart.service.RosterImportService;
import com.placesmart.placesmart.service.RosterService;
import com.placesmart.placesmart.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.util.*;

/** Everything the single admin of a college can do. All data is limited to that college. */
@Controller
@RequestMapping("/college")
@RequiredArgsConstructor
public class CollegeAdminController {
    private final UserRepository users;
    private final StudentProfileRepository profiles;
    private final RosterRepository roster;
    private final RosterService rosterService;
    private final RecruiterApprovalRepository approvals;
    private final JobPostRepository jobs;
    private final ApplicationRepository apps;
    private final PlacementService placement;
    private final ResumeService resumes;
    private final RosterImportService importer;
    private final JobFileService jobFiles;
    private final UserService userService;
    private final PasswordEncoder encoder;

    private User me(Principal p) { return users.findByEmail(p.getName()).orElseThrow(); }
    private College college(Principal p) { return me(p).getCollege(); }

    private static ResponseStatusException notFound() { return new ResponseStatusException(HttpStatus.NOT_FOUND); }

    private StudentProfile studentOf(Principal p, Long id) {
        StudentProfile s = profiles.findById(id).orElseThrow(CollegeAdminController::notFound);
        if (!s.getCollege().getId().equals(college(p).getId())) throw notFound();
        return s;
    }

    // ------------------------------------------------------------------ dashboard

    @GetMapping("/dashboard")
    public String dashboard(Principal p, Model model) {
        College c = college(p);
        long students = profiles.countByCollege(c);
        long placed = profiles.countByCollegeAndPlacedTrue(c);
        model.addAttribute("college", c);
        model.addAttribute("rosterSize", roster.countByCollege(c));
        model.addAttribute("students", students);
        model.addAttribute("placed", placed);
        model.addAttribute("placementRate", students == 0 ? 0 : Math.round(placed * 100.0 / students));
        model.addAttribute("pendingRecruiters", approvals.countByCollegeAndStatus(c, ApprovalStatus.PENDING));
        model.addAttribute("approvedRecruiters", approvals.countByCollegeAndStatus(c, ApprovalStatus.APPROVED));
        model.addAttribute("jobCount", jobs.findAllForCollege(c).size());
        return "college/dashboard";
    }

    // ------------------------------------------------------------------ students

    @GetMapping("/students")
    public String students(@RequestParam(defaultValue = "all") String filter,
                           @RequestParam(required = false) String q,
                           Principal p, Model model) {
        College c = college(p);
        List<StudentProfile> list = profiles.findByCollege(c, Sort.by("user.name"));
        if ("placed".equals(filter)) list = list.stream().filter(StudentProfile::isPlaced).toList();
        if (q != null && !q.isBlank()) {
            String needle = q.trim().toLowerCase(Locale.ROOT);
            list = list.stream().filter(s -> s.getUser().getName().toLowerCase(Locale.ROOT).contains(needle)
                    || s.getRollNo().toLowerCase(Locale.ROOT).contains(needle)
                    || s.getUser().getEmail().contains(needle)).toList();
        }
        model.addAttribute("students", list);
        model.addAttribute("filter", "placed".equals(filter) ? "placed" : "all");
        model.addAttribute("q", q == null ? "" : q);
        model.addAttribute("totalAll", profiles.countByCollege(c));
        model.addAttribute("totalPlaced", profiles.countByCollegeAndPlacedTrue(c));
        return "college/students";
    }

    @GetMapping("/students/{id}")
    public String student(@PathVariable Long id, Principal p, Model model) {
        StudentProfile s = studentOf(p, id);
        model.addAttribute("s", s);
        model.addAttribute("applications", apps.findByStudentOrderByAppliedAtDesc(s));
        model.addAttribute("base", "/college");
        return "student-detail";
    }

    @GetMapping("/students/{id}/resume")
    public ResponseEntity<byte[]> resume(@PathVariable Long id, Principal p) {
        StudentProfile s = studentOf(p, id);
        return resumes.download(s.getResumeStoredName(), s.getResumeFileName());
    }

    @PostMapping("/students/{id}/toggle")
    public String toggleStudent(@PathVariable Long id, @RequestParam(required = false) String back,
                                Principal p, RedirectAttributes ra) {
        StudentProfile s = studentOf(p, id);
        User u = s.getUser();
        u.setEnabled(!u.isEnabled());
        users.save(u);
        ra.addFlashAttribute("msg", u.getName() + (u.isEnabled() ? " enabled" : " disabled"));
        return "detail".equals(back) ? "redirect:/college/students/" + id : "redirect:/college/students";
    }

    /** Deletes the student's account and applications and removes the roll number from the list. */
    @PostMapping("/students/{id}/delete")
    public String deleteStudent(@PathVariable Long id, Principal p, RedirectAttributes ra) {
        StudentProfile s = studentOf(p, id);
        College c = s.getCollege();
        String name = s.getUser().getName();
        String roll = s.getRollNo();
        userService.removeStudent(s);
        rosterService.deleteByRoll(c, roll);
        ra.addFlashAttribute("msg", "Deleted " + name + " (" + roll + ")");
        return "redirect:/college/students";
    }

    // ------------------------------------------------------------------ student list (roll number + name)

    @GetMapping("/roster")
    public String rosterPage(Principal p, Model model) {
        model.addAttribute("entries", roster.findByCollegeOrderByRollNoAsc(college(p)));
        model.addAttribute("form", new RosterForm());
        return "college/roster";
    }

    @PostMapping("/roster")
    public String addRoster(@Valid @ModelAttribute("form") RosterForm form, BindingResult br,
                            Principal p, Model model, RedirectAttributes ra) {
        College c = college(p);
        if (br.hasErrors()) {
            model.addAttribute("entries", roster.findByCollegeOrderByRollNoAsc(c));
            return "college/roster";
        }
        RosterService.AddResult r = rosterService.addRows(c, RosterService.parseLines(form.getRollNumbers()));
        ra.addFlashAttribute(r.added() > 0 ? "msg" : "error", summary(r));
        return "redirect:/college/roster";
    }

    /** Upload a CSV or Excel file with Roll No and Name columns. */
    @PostMapping("/roster/upload")
    public String uploadRoster(@RequestParam("file") MultipartFile file, Principal p, RedirectAttributes ra) {
        try {
            RosterService.AddResult r = rosterService.addRows(college(p), importer.readStudents(file));
            ra.addFlashAttribute(r.added() > 0 ? "msg" : "error", summary(r));
        } catch (FormException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/college/roster";
    }

    @PostMapping("/roster/single")
    public String addSingle(@RequestParam String rollNo, @RequestParam String name,
                            Principal p, RedirectAttributes ra) {
        RosterService.AddResult r = rosterService.addRows(college(p),
                List.of(new RosterService.Row(rollNo, name)));
        if (r.added() == 1) {
            ra.addFlashAttribute("msg", "Added " + RosterService.normalize(rollNo) + " - " + RosterService.cleanName(name));
        } else if (!r.duplicates().isEmpty()) {
            ra.addFlashAttribute("error", "This roll number is already in your list.");
        } else {
            ra.addFlashAttribute("error", "Enter a valid roll number and a name (letters only).");
        }
        return "redirect:/college/roster";
    }

    private static String summary(RosterService.AddResult r) {
        StringBuilder msg = new StringBuilder("Added " + r.added() + " student(s).");
        if (!r.duplicates().isEmpty()) msg.append(" Already listed (").append(r.duplicates().size()).append("): ")
                .append(String.join(", ", r.duplicates().subList(0, Math.min(10, r.duplicates().size())))).append(r.duplicates().size() > 10 ? "..." : "").append(".");
        if (!r.invalid().isEmpty()) msg.append(" Skipped - roll number or name missing/invalid (").append(r.invalid().size()).append("): ")
                .append(String.join(", ", r.invalid().subList(0, Math.min(10, r.invalid().size())))).append(r.invalid().size() > 10 ? "..." : "").append(".");
        return msg.toString();
    }

    @PostMapping("/roster/{id}/delete")
    public String deleteRoster(@PathVariable Long id, Principal p, RedirectAttributes ra) {
        try {
            rosterService.remove(college(p), id);
            ra.addFlashAttribute("msg", "Student removed from the list");
        } catch (RuntimeException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/college/roster";
    }

    // ------------------------------------------------------------------ recruiter verification

    @GetMapping("/recruiters")
    public String recruiters(Principal p, Model model) {
        model.addAttribute("approvals", approvals.findByCollegeOrderByRequestedAtDesc(college(p)));
        return "college/recruiters";
    }

    @PostMapping("/recruiters/{id}/decision")
    public String decide(@PathVariable Long id, @RequestParam String action, Principal p, RedirectAttributes ra) {
        RecruiterApproval a = approvals.findById(id).orElseThrow(CollegeAdminController::notFound);
        if (!a.getCollege().getId().equals(college(p).getId())) throw notFound();
        switch (action) {
            case "approve" -> a.setStatus(ApprovalStatus.APPROVED);
            case "reject", "revoke" -> a.setStatus(ApprovalStatus.REJECTED);
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        approvals.save(a);
        ra.addFlashAttribute("msg", a.getRecruiter().getCompanyName() + ": " + a.getStatus());
        return "redirect:/college/recruiters";
    }

    // ------------------------------------------------------------------ jobs

    @GetMapping("/jobs")
    public String jobList(Principal p, Model model) {
        User admin = me(p);
        List<JobPost> list = jobs.findAllForCollege(admin.getCollege());
        Map<Long, Long> counts = new HashMap<>();
        list.forEach(j -> counts.put(j.getId(), apps.countByJob(j)));
        model.addAttribute("jobs", list);
        model.addAttribute("counts", counts);
        model.addAttribute("meId", admin.getId());
        return "college/jobs";
    }

    private void jobFormModel(Model model) {
        model.addAttribute("action", "/college/jobs");
        model.addAttribute("backUrl", "/college/jobs");
        model.addAttribute("askCompany", true);
        model.addAttribute("subtitle", "This job is visible only to students of your college.");
    }

    @GetMapping("/jobs/new")
    public String newJob(Model model) {
        model.addAttribute("form", new JobForm());
        jobFormModel(model);
        return "job-form";
    }

    /** Upload a job description file: fills the form with the description, skills and other details found in it. */
    @PostMapping("/jobs/extract")
    public String extractJob(@RequestParam("file") MultipartFile file, Model model) {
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
                ra.addFlashAttribute("msg", "Job posted. Your students can see it now.");
                return "redirect:/college/jobs";
            } catch (FormException e) {
                FormSupport.attach(br, model, e);
            }
        }
        jobFormModel(model);
        return "job-form";
    }

    @PostMapping("/jobs/{id}/toggle")
    public String toggleJob(@PathVariable Long id, Principal p, RedirectAttributes ra) {
        JobPost j = jobs.findById(id).orElseThrow(CollegeAdminController::notFound);
        boolean reopen = !j.isActive();
        try {
            placement.setActive(id, reopen, me(p));
            ra.addFlashAttribute("msg", reopen ? "Job re-opened" : "Job closed");
        } catch (RuntimeException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/college/jobs";
    }

    @GetMapping("/jobs/{id}/applicants")
    public String applicants(@PathVariable Long id, Principal p, Model model, RedirectAttributes ra) {
        JobPost job = jobs.findById(id).orElseThrow(CollegeAdminController::notFound);
        if (!job.getPostedBy().getId().equals(me(p).getId())) {
            ra.addFlashAttribute("error", "Applicants of recruiter jobs are managed by the recruiter.");
            return "redirect:/college/jobs";
        }
        model.addAttribute("job", job);
        model.addAttribute("applications", apps.findByJobOrderByMatchScoreDesc(job));
        model.addAttribute("statuses", ApplicationStatus.values());
        model.addAttribute("base", "/college");
        model.addAttribute("backUrl", "/college/jobs");
        return "applicants";
    }

    @PostMapping("/applications/{id}/status")
    public String updateStatus(@PathVariable Long id, @RequestParam ApplicationStatus status,
                               Principal p, RedirectAttributes ra) {
        Long jobId = apps.findById(id).orElseThrow(CollegeAdminController::notFound).getJob().getId();
        try {
            placement.updateStatus(id, status, me(p));
            ra.addFlashAttribute("msg", "Status updated to " + status);
        } catch (RuntimeException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/college/jobs/" + jobId + "/applicants";
    }

    // ------------------------------------------------------------------ account

    @GetMapping("/password")
    public String passwordPage(Model model) {
        model.addAttribute("passwordForm", new PasswordChangeForm());
        return "college/password";
    }

    @PostMapping("/password")
    public String changePassword(@Valid @ModelAttribute("passwordForm") PasswordChangeForm pf, BindingResult br,
                                 Principal p, RedirectAttributes ra) {
        User u = me(p);
        FormSupport.passwordsMatch(br, pf.getNewPassword(), pf.getConfirmPassword(), "confirmPassword");
        if (!br.hasFieldErrors("currentPassword") && !encoder.matches(pf.getCurrentPassword(), u.getPassword())) {
            br.rejectValue("currentPassword", "wrong", "Current password is incorrect");
        }
        if (br.hasErrors()) return "college/password";
        u.setPassword(encoder.encode(pf.getNewPassword()));
        users.save(u);
        ra.addFlashAttribute("msg", "Password changed.");
        return "redirect:/college/dashboard";
    }
}