package com.placesmart.placesmart.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** A recruiter's request to hire from one college; the college admin approves or rejects it. */
@Entity
@Table(name = "recruiter_approvals",
       uniqueConstraints = @UniqueConstraint(columnNames = {"recruiter_id", "college_id"}))
@Getter @Setter @NoArgsConstructor
public class RecruiterApproval {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "recruiter_id")
    private User recruiter;

    @ManyToOne(optional = false)
    @JoinColumn(name = "college_id")
    private College college;

    @Enumerated(EnumType.STRING)
    private ApprovalStatus status = ApprovalStatus.PENDING;

    private LocalDateTime requestedAt = LocalDateTime.now();
}
