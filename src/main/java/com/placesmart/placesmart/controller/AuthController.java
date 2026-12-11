package com.placesmart.placesmart.controller;

import com.placesmart.placesmart.dto.CollegeApplicationForm;
import com.placesmart.placesmart.dto.RecruiterSignupForm;
import com.placesmart.placesmart.dto.StudentSignupForm;
import com.placesmart.placesmart.repository.CollegeRepository;
import com.placesmart.placesmart.service.FormException;
import com.placesmart.placesmart.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import com.placesmart.placesmart.dto.ForgotPasswordForm;
import com.placesmart.placesmart.dto.ResetPasswordForm;
import com.placesmart.placesmart.service.PasswordResetService;
@Controller
@RequiredArgsConstructor
public class AuthController {
    private final UserService userService;
    private final CollegeRepository colleges;
    private final PasswordResetService resets;
    @GetMapping("/")
    public String home() { return "index"; }

    @GetMapping("/login")
    public String login() { return "login"; }

    /** Chooser: student / college / recruiter. */
    @GetMapping("/register")
    public String chooser() { return "register"; }

    // ---------------------------------------------------------------- student

    @GetMapping("/register/student")
    public String studentForm(Model model) {
        model.addAttribute("form", new StudentSignupForm());
        model.addAttribute("colleges", colleges.findByVerifiedTrueOrderByNameAsc());
        return "register-student";
    }

    @PostMapping("/register/student")
    public String studentSubmit(@Valid @ModelAttribute("form") StudentSignupForm form, BindingResult br,
                                Model model, RedirectAttributes ra) {
        FormSupport.passwordsMatch(br, form.getPassword(), form.getConfirmPassword(), "confirmPassword");
        if (!br.hasErrors()) {
            try {
                userService.registerStudent(form, false);
                ra.addFlashAttribute("msg", "Account created. Please log in.");
                return "redirect:/login";
            } catch (FormException e) {
                FormSupport.attach(br, model, e);
            }
        }
        model.addAttribute("colleges", colleges.findByVerifiedTrueOrderByNameAsc());
        return "register-student";
    }

    // ---------------------------------------------------------------- college

    @GetMapping("/register/college")
    public String collegeForm(Model model) {
        model.addAttribute("form", new CollegeApplicationForm());
        return "register-college";
    }

    @PostMapping("/register/college")
    public String collegeSubmit(@Valid @ModelAttribute("form") CollegeApplicationForm form, BindingResult br,
                                Model model, RedirectAttributes ra) {
        if (!br.hasErrors()) {
            try {
                userService.applyCollege(form);
                ra.addFlashAttribute("msg", "Application received. Once the PlaceSmart team accepts your college, "
                        + "your admin login details will be emailed to " + form.getEmail().trim() + ".");
                return "redirect:/login";
            } catch (FormException e) {
                FormSupport.attach(br, model, e);
            }
        }
        return "register-college";
    }

    // ---------------------------------------------------------------- recruiter

    @GetMapping("/register/recruiter")
    public String recruiterForm(Model model) {
        model.addAttribute("form", new RecruiterSignupForm());
        model.addAttribute("colleges", colleges.findByVerifiedTrueOrderByNameAsc());
        return "register-recruiter";
    }

    @PostMapping("/register/recruiter")
    public String recruiterSubmit(@Valid @ModelAttribute("form") RecruiterSignupForm form, BindingResult br,
                                  Model model, RedirectAttributes ra) {
        FormSupport.passwordsMatch(br, form.getPassword(), form.getConfirmPassword(), "confirmPassword");
        if (!br.hasErrors()) {
            try {
                userService.registerRecruiter(form);
                ra.addFlashAttribute("msg",
                        "Account created. You can post jobs once a college admin verifies you.");
                return "redirect:/login";
            } catch (FormException e) {
                FormSupport.attach(br, model, e);
            }
        }
        model.addAttribute("colleges", colleges.findByVerifiedTrueOrderByNameAsc());
        return "register-recruiter";
    }
        // ---------------------------------------------------------------- forgot / reset password

    @GetMapping("/forgot-password")
    public String forgotForm(Model model) {
        model.addAttribute("form", new ForgotPasswordForm());
        return "forgot-password";
    }

    @PostMapping("/forgot-password")
    public String forgotSubmit(@Valid @ModelAttribute("form") ForgotPasswordForm form, BindingResult br,
                               RedirectAttributes ra) {
        if (br.hasErrors()) return "forgot-password";
        resets.requestReset(form.getEmail());
        ra.addFlashAttribute("msg", "If that email is registered, a password reset link has been sent. It is valid for 30 minutes.");
        return "redirect:/login";
    }

    @GetMapping("/reset-password")
    public String resetForm(@RequestParam String token, Model model, RedirectAttributes ra) {
        if (!resets.isValid(token)) {
            ra.addFlashAttribute("error", "This reset link is invalid or has expired. Please request a new one.");
            return "redirect:/forgot-password";
        }
        ResetPasswordForm f = new ResetPasswordForm();
        f.setToken(token);
        model.addAttribute("form", f);
        return "reset-password";
    }

    @PostMapping("/reset-password")
    public String resetSubmit(@Valid @ModelAttribute("form") ResetPasswordForm form, BindingResult br,
                              Model model, RedirectAttributes ra) {
        FormSupport.passwordsMatch(br, form.getNewPassword(), form.getConfirmPassword(), "confirmPassword");
        if (!br.hasErrors()) {
            try {
                resets.resetPassword(form.getToken(), form.getNewPassword());
                ra.addFlashAttribute("msg", "Password changed. Please log in with your new password.");
                return "redirect:/login";
            } catch (FormException e) {
                model.addAttribute("error", e.getMessage());
            }
        }
        return "reset-password";
    }
}
