package com.placesmart.placesmart.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "student_profiles")
@Getter @Setter @NoArgsConstructor
public class StudentProfile {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(optional = false)
    @JoinColumn(name = "user_id", unique = true)
    private User user;

    private String rollNo;
    private String branch;
    private String phone;
    private Double cgpa;
    private Integer graduationYear;

    @Column(length = 500)
    private String skills;                 // comma separated: java, spring, sql

    @Column(columnDefinition = "TEXT")
    private String resumeSummary;          // used by the AI matcher

    private boolean placed;
}