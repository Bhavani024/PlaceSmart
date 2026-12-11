package com.placesmart.placesmart.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter @Setter
public class RosterForm {
    @NotBlank(message = "Enter at least one roll number")
    @Size(max = 50000, message = "Too many roll numbers in one go (max 50,000 characters)")
    private String rollNumbers;
}
