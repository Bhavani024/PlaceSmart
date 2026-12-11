package com.placesmart.placesmart.dto;

import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

/** Everything a student may edit. Name, roll number and college are deliberately absent. */
@Getter @Setter
public class ProfileForm {
    @NotBlank(message = "Email is required")
    @Size(max = 120, message = "Email is too long")
    @Pattern(regexp = Patterns.EMAIL, message = Patterns.EMAIL_MSG)
    private String email;

    @NotBlank(message = "Branch is required")
    @Size(max = 50, message = "Branch is too long")
    private String branch;

    @NotBlank(message = "Phone is required")
    @Pattern(regexp = Patterns.PHONE, message = Patterns.PHONE_MSG)
    private String phone;

    @NotNull(message = "CGPA is required")
    @DecimalMin(value = "0.0", message = "CGPA cannot be negative")
    @DecimalMax(value = "10.0", message = "CGPA cannot be more than 10")
    private Double cgpa;

    @NotNull(message = "Number of backlogs is required (enter 0 if none)")
    @Min(value = 0, message = "Backlogs cannot be negative")
    @Max(value = 50, message = "Backlogs value is too high")
    private Integer backlogs;

    @NotNull(message = "Graduation year is required")
    @Min(value = 2020, message = "Graduation year must be 2020 or later")
    @Max(value = 2040, message = "Graduation year must be 2040 or earlier")
    private Integer graduationYear;

    @Size(max = 500, message = "Skills list is too long (max 500 characters)")
    private String skills;

    @Size(max = 3000, message = "Summary is too long (max 3000 characters)")
    private String resumeSummary;
}
