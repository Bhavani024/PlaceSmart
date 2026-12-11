package com.placesmart.placesmart.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter @Setter
public class ForgotPasswordForm {
    @NotBlank(message = "Email is required")
    @Size(max = 120, message = "Email is too long")
    @Pattern(regexp = Patterns.EMAIL, message = Patterns.EMAIL_MSG)
    private String email;
}