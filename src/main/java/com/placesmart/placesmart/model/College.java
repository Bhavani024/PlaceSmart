package com.placesmart.placesmart.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * A college that applied to join. It has no admin account until the application admin accepts it;
 * accepting creates the one and only admin account and emails the login details.
 */
@Entity
@Table(name = "colleges")
@Getter @Setter @NoArgsConstructor
public class College {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 150)
    private String name;

    @Column(length = 255)
    private String address;

    @Column(length = 100)
    private String city;

    /** Person who applied on behalf of the college; becomes the admin when accepted. */
    @Column(length = 80)
    private String contactName;
    @Column(length = 120)
    private String contactEmail;
    @Column(length = 20)
    private String contactPhone;

    /** True once accepted (and not suspended). Unverified colleges cannot be used. */
    private boolean verified = false;
    private boolean rejected = false;

    /** The one and only admin account of this college; null until the application is accepted. */
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "admin_id", unique = true)
    private User admin;

    private LocalDateTime createdAt = LocalDateTime.now();
}
