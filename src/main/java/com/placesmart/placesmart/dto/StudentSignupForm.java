package com.placesmart.placesmart.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/** Student account creation: verified against the college's roll-number list. */
@Getter @Setter
public class StudentSignupForm {
    @NotBlank(message = "Name is required")
    @Size(min = 2, max = 80, message = "Name must be 2-80 characters")
    @Pattern(regexp = Patterns.PERSON_NAME, message = Patterns.PERSON_NAME_MSG)
    private String name;

    @NotBlank(message = "Roll number is required")
    @Pattern(regexp = Patterns.ROLL_NO, message = Patterns.ROLL_NO_MSG)
    private String rollNo;

    @NotBlank(message = "Email is required")
    @Size(max = 120, message = "Email is too long")
    @Pattern(regexp = Patterns.EMAIL, message = Patterns.EMAIL_MSG)
    private String email;

    @NotBlank(message = "Password is required")
    @Size(min = 8, max = 64, message = "Password must be 8-64 characters")
    @Pattern(regexp = Patterns.PASSWORD, message = Patterns.PASSWORD_MSG)
    private String password;

    @NotBlank(message = "Please confirm your password")
    private String confirmPassword;

    @NotNull(message = "Select your college")
    private Long collegeId;
}
