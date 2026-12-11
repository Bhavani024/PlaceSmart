package com.placesmart.placesmart.controller;

import com.placesmart.placesmart.dto.PasswordChangeForm;
import com.placesmart.placesmart.model.User;
import com.placesmart.placesmart.repository.UserRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;

/** Change-password page available to every logged-in user. */
@Controller
@RequestMapping("/account")
@RequiredArgsConstructor
public class AccountController {
    private final UserRepository users;
    private final PasswordEncoder encoder;

    @GetMapping("/password")
    public String page(Model model) {
        model.addAttribute("passwordForm", new PasswordChangeForm());
        return "account-password";
    }

    @PostMapping("/password")
    public String change(@Valid @ModelAttribute("passwordForm") PasswordChangeForm pf, BindingResult br,
                         Principal p, RedirectAttributes ra) {
        User u = users.findByEmail(p.getName()).orElseThrow();
        FormSupport.passwordsMatch(br, pf.getNewPassword(), pf.getConfirmPassword(), "confirmPassword");
        if (!br.hasFieldErrors("currentPassword") && !encoder.matches(pf.getCurrentPassword(), u.getPassword())) {
            br.rejectValue("currentPassword", "wrong", "Current password is incorrect");
        }
        if (br.hasErrors()) return "account-password";
        u.setPassword(encoder.encode(pf.getNewPassword()));
        users.save(u);
        ra.addFlashAttribute("msg", "Password changed.");
        return "redirect:/account/password";
    }
}