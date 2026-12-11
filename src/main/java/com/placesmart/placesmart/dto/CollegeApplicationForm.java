package com.placesmart.placesmart.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/** A college applying to join PlaceSmart (also used when the application admin adds a college). */
@Getter @Setter
public class CollegeApplicationForm {
    @NotBlank(message = "College name is required")
    @Size(min = 3, max = 150, message = "College name must be 3-150 characters")
    private String collegeName;

    @NotBlank(message = "Address is required")
    @Size(min = 5, max = 255, message = "Address must be 5-255 characters")
    private String address;

    @NotBlank(message = "City is required")
    @Size(max = 100, message = "City is too long")
    private String city;

    @NotBlank(message = "Contact person name is required")
    @Size(min = 2, max = 80, message = "Name must be 2-80 characters")
    @Pattern(regexp = Patterns.PERSON_NAME, message = Patterns.PERSON_NAME_MSG)
    private String name;

    @NotBlank(message = "Official email is required")
    @Size(max = 120, message = "Email is too long")
    @Pattern(regexp = Patterns.EMAIL, message = Patterns.EMAIL_MSG)
    private String email;

    @NotBlank(message = "Phone is required")
    @Pattern(regexp = "^[0-9+\\- ]{8,15}$", message = "Enter a valid phone number (8-15 digits)")
    private String phone;
}
