package com.placesmart.placesmart.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A roll number that a college admin has allowed to sign up. A student can only create an
 * account if (college, rollNo) exists here and has not been used yet.
 */
@Entity
@Table(name = "roster_entries",
       uniqueConstraints = @UniqueConstraint(columnNames = {"college_id", "roll_no"}))
@Getter @Setter @NoArgsConstructor
public class RosterEntry {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "college_id")
    private College college;

    @Column(name = "roll_no", nullable = false, length = 30)
    private String rollNo;            // always stored trimmed + upper-case

        @Column(length = 80)
    private String studentName;          // as recorded by the college; the student's name must match it at sign-up

    private boolean registered = false;
}
