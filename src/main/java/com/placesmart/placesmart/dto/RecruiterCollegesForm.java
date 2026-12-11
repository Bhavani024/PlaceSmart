package com.placesmart.placesmart.dto;

import jakarta.validation.constraints.NotEmpty;
import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Getter @Setter
public class RecruiterCollegesForm {
    @NotEmpty(message = "Select at least one college")
    private List<Long> collegeIds = new ArrayList<>();
}
