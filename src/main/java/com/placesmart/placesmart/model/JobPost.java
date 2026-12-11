package com.placesmart.placesmart.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "job_posts")
@Getter @Setter @NoArgsConstructor
public class JobPost {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(length = 500)
    private String requiredSkills;         // comma separated

    private Double minCgpa = 0.0;
    private Integer maxBacklogs;           // null = no limit
    private String allowedBranches;        // comma separated, blank = all
    private Double salaryLpa;
    private String location;
    private LocalDate deadline;

    private boolean active = true;

    private String companyName;

    /** Recruiter or college admin who created the posting. */
    @ManyToOne(optional = false)
    @JoinColumn(name = "posted_by_id")
    private User postedBy;

    /**
     * Set only when a college admin posted the job: then the job is visible to that college only.
     * Null for recruiter jobs, which are visible to every college that approved the recruiter.
     */
    @ManyToOne
    @JoinColumn(name = "college_id")
    private College college;

    private LocalDateTime createdAt = LocalDateTime.now();
}
