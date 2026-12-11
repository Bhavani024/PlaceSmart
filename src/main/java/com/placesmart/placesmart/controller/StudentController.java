package com.placesmart.placesmart.controller;

import com.placesmart.placesmart.dto.PasswordChangeForm;
import com.placesmart.placesmart.dto.ProfileForm;
import com.placesmart.placesmart.model.StudentProfile;
import com.placesmart.placesmart.model.User;
import com.placesmart.placesmart.repository.ApplicationRepository;
import com.placesmart.placesmart.repository.JobPostRepository;
import com.placesmart.placesmart.repository.StudentProfileRepository;
import com.placesmart.placesmart.repository.UserRepository;
import com.placesmart.placesmart.service.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.Set;

@Controller
@RequestMapping("/student")
@RequiredArgsConstructor
public class StudentController {
    private final StudentProfileRepository profiles;
    private final ApplicationRepository apps;
    private final JobPostRepository jobPosts;
    private final UserRepository users;
    private final PlacementService placement;
    private final ResumeService resumes;
    private final SkillExtractor extractor;
    private final PasswordEncoder encoder;

    private StudentProfile me(Principal p) {
        return profiles.findByUserEmail(p.getName()).orElseThrow();
    }

    // ------------------------------------------------------------------ dashboard

    @GetMapping("/dashboard")
    public String dashboard(Principal p, Model model) {
        StudentProfile s = me(p);
        List<JobMatch> all = placement.recommend(s);
        model.addAttribute("profile", s);
        model.addAttribute("top", all.stream().filter(JobMatch::isEligible).limit(3).toList());
        model.addAttribute("applications", apps.findByStudentOrderByAppliedAtDesc(s).size());
        model.addAttribute("openJobs", all.size());
        boolean incomplete = s.getCgpa() == null || s.getBacklogs() == null
                || s.getSkills() == null || s.getSkills().isBlank() || s.getResumeStoredName() == null;
        model.addAttribute("incomplete", incomplete);
        return "student/dashboard";
    }

    // ------------------------------------------------------------------ profile

    private ProfileForm toForm(StudentProfile s) {
        ProfileForm f = new ProfileForm();
        f.setEmail(s.getUser().getEmail());
        f.setBranch(s.getBranch());
        f.setPhone(s.getPhone());
        f.setCgpa(s.getCgpa());
        f.setBacklogs(s.getBacklogs());
        f.setGraduationYear(s.getGraduationYear());
        f.setSkills(s.getSkills());
        f.setResumeSummary(s.getResumeSummary());
        return f;
    }

    @GetMapping("/profile")
    public String profile(Principal p, Model model) {
        StudentProfile s = me(p);
        model.addAttribute("profile", s);
        model.addAttribute("form", toForm(s));
        model.addAttribute("passwordForm", new PasswordChangeForm());
        return "student/profile";
    }

    @PostMapping("/profile")
    public String saveProfile(@Valid @ModelAttribute("form") ProfileForm form, BindingResult br,
                              @RequestParam(value = "resume", required = false) MultipartFile resume,
                              Principal p, Model model, RedirectAttributes ra,
                              HttpServletRequest req, HttpServletResponse res, Authentication auth) {
        StudentProfile s = me(p);
        User user = s.getUser();

        String newEmail = form.getEmail() == null ? "" : form.getEmail().trim().toLowerCase(Locale.ROOT);
        boolean emailChanged = !br.hasFieldErrors("email") && !newEmail.equals(user.getEmail());
        if (emailChanged && users.existsByEmailIgnoreCase(newEmail)) {
            br.rejectValue("email", "taken", "This email is already registered");
        }

        ResumeService.StoredResume stored = null;
        if (!br.hasErrors() && resume != null && !resume.isEmpty()) {
            try {
                stored = resumes.store(resume, s.getId());
            } catch (FormException e) {
                model.addAttribute("resumeError", e.getMessage());
            }
        }
        if (br.hasErrors() || model.containsAttribute("resumeError")) {
            model.addAttribute("profile", s);
            model.addAttribute("passwordForm", new PasswordChangeForm());
            return "student/profile";
        }

        s.setBranch(form.getBranch().trim());
        s.setPhone(form.getPhone().trim());
        s.setCgpa(form.getCgpa());
        s.setBacklogs(form.getBacklogs());
        s.setGraduationYear(form.getGraduationYear());
        s.setResumeSummary(form.getResumeSummary());

        String skills = form.getSkills();
        String message = "Profile updated. Your job matches have been refreshed.";
        if (stored != null) {
            resumes.deleteQuietly(s.getResumeStoredName());
            s.setResumeFileName(stored.originalName());
            s.setResumeStoredName(stored.storedName());
            s.setResumeText(stored.text());
            Set<String> found = extractor.extract(stored.text(), SkillExtractor.splitAll(jobPosts.findAllRequiredSkills()));
            skills = MatchingService.mergeSkills(skills, found);
            message = found.isEmpty()
                    ? "Resume uploaded, but no known skills were detected - please add your skills manually."
                    : "Resume uploaded. Skills detected: " + String.join(", ", found) + ".";
        } else {
            skills = MatchingService.mergeSkills(skills, null);
        }
        s.setSkills(skills);
        profiles.save(s);

        if (emailChanged) {
            user.setEmail(newEmail);
            users.save(user);
            new SecurityContextLogoutHandler().logout(req, res, auth);   // the login name changed
            return "redirect:/login?emailChanged";
        }
        ra.addFlashAttribute("msg", message);
        return "redirect:/student/profile";
    }

    @PostMapping("/password")
    public String changePassword(@Valid @ModelAttribute("passwordForm") PasswordChangeForm pf, BindingResult br,
                                 Principal p, Model model, RedirectAttributes ra) {
        StudentProfile s = me(p);
        User user = s.getUser();
        FormSupport.passwordsMatch(br, pf.getNewPassword(), pf.getConfirmPassword(), "confirmPassword");
        if (!br.hasFieldErrors("currentPassword") && !encoder.matches(pf.getCurrentPassword(), user.getPassword())) {
            br.rejectValue("currentPassword", "wrong", "Current password is incorrect");
        }
        if (br.hasErrors()) {
            model.addAttribute("profile", s);
            model.addAttribute("form", toForm(s));
            model.addAttribute("openPasswordCard", true);
            return "student/profile";
        }
        user.setPassword(encoder.encode(pf.getNewPassword()));
        users.save(user);
        ra.addFlashAttribute("msg", "Password changed.");
        return "redirect:/student/profile";
    }

    @GetMapping("/resume")
    public ResponseEntity<byte[]> myResume(Principal p) {
        StudentProfile s = me(p);
        return resumes.download(s.getResumeStoredName(), s.getResumeFileName());
    }

    // ------------------------------------------------------------------ jobs

    @GetMapping("/jobs")
    public String jobs(Principal p, Model model) {
        model.addAttribute("matches", placement.recommend(me(p)));
        model.addAttribute("profile", me(p));
        return "student/jobs";
    }

    @GetMapping("/jobs/{id}")
    public String jobDetail(@PathVariable Long id, Principal p, Model model) {
        StudentProfile s = me(p);
        try {
            model.addAttribute("m", placement.matchFor(s, id));
        } catch (NoSuchElementException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Job not found");
        }
        model.addAttribute("profile", s);
        return "student/job-detail";
    }

    @PostMapping("/jobs/{id}/apply")
    public String apply(@PathVariable Long id, @RequestParam(defaultValue = "list") String from,
                        Principal p, RedirectAttributes ra) {
        try {
            placement.apply(me(p), id);
            ra.addFlashAttribute("msg", "Application submitted!");
        } catch (RuntimeException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "detail".equals(from) ? "redirect:/student/jobs/" + id : "redirect:/student/jobs";
    }

    @GetMapping("/applications")
    public String applications(Principal p, Model model) {
        model.addAttribute("applications", apps.findByStudentOrderByAppliedAtDesc(me(p)));
        return "student/applications";
    }
}
