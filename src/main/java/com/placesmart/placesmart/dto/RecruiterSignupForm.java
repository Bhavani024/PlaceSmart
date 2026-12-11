package com.placesmart.placesmart.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Getter @Setter
public class RecruiterSignupForm {
    @NotBlank(message = "Name is required")
    @Size(min = 2, max = 80, message = "Name must be 2-80 characters")
    @Pattern(regexp = Patterns.PERSON_NAME, message = Patterns.PERSON_NAME_MSG)
    private String name;

    @NotBlank(message = "Company name is required")
    @Size(min = 2, max = 120, message = "Company name must be 2-120 characters")
    private String companyName;

    @NotBlank(message = "Work email is required")
    @Size(max = 120, message = "Email is too long")
    @Pattern(regexp = Patterns.EMAIL, message = Patterns.EMAIL_MSG)
    private String email;

    @NotBlank(message = "Password is required")
    @Size(min = 8, max = 64, message = "Password must be 8-64 characters")
    @Pattern(regexp = Patterns.PASSWORD, message = Patterns.PASSWORD_MSG)
    private String password;

    @NotBlank(message = "Please confirm your password")
    private String confirmPassword;

    @NotEmpty(message = "Select at least one college you want to hire from")
    private List<Long> collegeIds = new ArrayList<>();
}
