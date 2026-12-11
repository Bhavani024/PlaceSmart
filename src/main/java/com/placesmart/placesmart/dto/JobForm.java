package com.placesmart.placesmart.dto;

import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

@Getter @Setter
public class JobForm {
    @NotBlank(message = "Job title is required")
    @Size(min = 3, max = 120, message = "Title must be 3-120 characters")
    private String title;

    /** Required only when a college admin posts on behalf of a company. */
    @Size(max = 120, message = "Company name is too long")
    private String companyName;

    @NotBlank(message = "Location is required")
    @Size(max = 100, message = "Location is too long")
    private String location;

    @NotBlank(message = "Description is required")
    @Size(min = 20, max = 5000, message = "Description must be 20-5000 characters")
    private String description;

    @NotBlank(message = "Required skills are required")
    @Size(max = 500, message = "Skills list is too long (max 500 characters)")
    private String requiredSkills;

    @NotNull(message = "Minimum CGPA is required (use 0 for no limit)")
    @DecimalMin(value = "0.0", message = "CGPA cannot be negative")
    @DecimalMax(value = "10.0", message = "CGPA cannot be more than 10")
    private Double minCgpa = 0.0;

    @Min(value = 0, message = "Backlogs cannot be negative")
    @Max(value = 50, message = "Backlogs limit is too high")
    private Integer maxBacklogs;           // blank = no limit

    @Size(max = 200, message = "Branch list is too long")
    private String allowedBranches;

    @NotNull(message = "Salary is required")
    @DecimalMin(value = "0.1", message = "Salary must be greater than 0")
    @DecimalMax(value = "500.0", message = "Salary looks too high (LPA)")
    private Double salaryLpa;

    @NotNull(message = "Deadline is required")
    @FutureOrPresent(message = "Deadline cannot be in the past")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate deadline;
}
