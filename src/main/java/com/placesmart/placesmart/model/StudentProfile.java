package com.placesmart.placesmart.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "student_profiles",
       uniqueConstraints = @UniqueConstraint(columnNames = {"college_id", "roll_no"}))
@Getter @Setter @NoArgsConstructor
public class StudentProfile {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(optional = false)
    @JoinColumn(name = "user_id", unique = true)
    private User user;

    @ManyToOne(optional = false)
    @JoinColumn(name = "college_id")
    private College college;

    /** Fixed at sign-up (verified against the college roster). Students cannot change it. */
    @Column(name = "roll_no", nullable = false, length = 30)
    private String rollNo;

    private String branch;
    private String phone;
    private Double cgpa;
    private Integer backlogs;
    private Integer graduationYear;

    @Column(length = 500)
    private String skills;                 // comma separated: java, spring, sql

    @Column(columnDefinition = "TEXT")
    private String resumeSummary;          // optional free text written by the student

    @Column(columnDefinition = "TEXT")
    private String resumeText;             // text extracted from the uploaded resume

    private String resumeFileName;         // original name, for display / download
    private String resumeStoredName;       // name on disk

    private boolean placed;
    private Double placedSalaryLpa;        // highest package among SELECTED applications
}
