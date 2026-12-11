package com.placesmart.placesmart.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter @Setter
public class PasswordChangeForm {
    @NotBlank(message = "Current password is required")
    private String currentPassword;

    @NotBlank(message = "New password is required")
    @Size(min = 8, max = 64, message = "Password must be 8-64 characters")
    @Pattern(regexp = Patterns.PASSWORD, message = Patterns.PASSWORD_MSG)
    private String newPassword;

    @NotBlank(message = "Please confirm the new password")
    private String confirmPassword;
}
