package com.placesmart.placesmart.model;

/**
 * ADMIN         - whole-application administrator (super admin).
 * COLLEGE_ADMIN - the single administrator of one verified college.
 * STUDENT       - a student whose roll number was added by their college admin.
 * RECRUITER     - a company recruiter, verified per college by that college's admin.
 */
public enum Role { ADMIN, COLLEGE_ADMIN, STUDENT, RECRUITER }
