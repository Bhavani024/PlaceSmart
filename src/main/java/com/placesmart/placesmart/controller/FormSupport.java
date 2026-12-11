package com.placesmart.placesmart.controller;

import com.placesmart.placesmart.service.FormException;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;

/** Small helpers shared by the form controllers. */
final class FormSupport {
    private FormSupport() {}

    static void passwordsMatch(BindingResult br, String password, String confirm, String confirmField) {
        if (password != null && confirm != null && !br.hasFieldErrors(confirmField) && !password.equals(confirm)) {
            br.rejectValue(confirmField, "mismatch", "Passwords do not match");
        }
    }

    /** Shows a service-side validation problem next to its field, or as a general alert. */
    static void attach(BindingResult br, Model model, FormException e) {
        if (e.getField() != null && br.getFieldType(e.getField()) != null) {
            br.rejectValue(e.getField(), "invalid", e.getMessage());
        } else {
            model.addAttribute("error", e.getMessage());
        }
    }
}
