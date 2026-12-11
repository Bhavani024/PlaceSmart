package com.placesmart.placesmart.service;

import com.placesmart.placesmart.dto.CollegeApplicationForm;
import com.placesmart.placesmart.dto.RecruiterSignupForm;
import com.placesmart.placesmart.dto.StudentSignupForm;
import com.placesmart.placesmart.model.*;
import com.placesmart.placesmart.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class UserService {
    private final UserRepository users;
    private final StudentProfileRepository profiles;
    private final CollegeRepository colleges;
    private final RosterRepository roster;
    private final RecruiterApprovalRepository approvals;
    private final ApplicationRepository apps;
    private final JobPostRepository jobs;
    private final PlacementService placement;
    private final ResumeService resumes;
    private final PasswordEncoder encoder;

    // ------------------------------------------------------------------ registration

    public record AcceptResult(College college, String adminName, String adminEmail, String tempPassword) {}

    /** A college applies to join. No login is created yet - the application admin must accept it first. */
    @Transactional
    public College applyCollege(CollegeApplicationForm f) {
        String collegeName = f.getCollegeName().trim().replaceAll("\\s+", " ");
        if (colleges.existsByNameIgnoreCase(collegeName))
            throw new FormException("collegeName", "A college with this name has already applied or is registered.");
        String email = cleanEmail(f.getEmail());
        if (users.existsByEmailIgnoreCase(email) || colleges.existsByContactEmailIgnoreCase(email))
            throw new FormException("email", "This email is already used by another account or application");

        College c = new College();
        c.setName(collegeName);
        c.setAddress(f.getAddress().trim());
        c.setCity(f.getCity().trim());
        c.setContactName(f.getName().trim().replaceAll("\\s+", " "));
        c.setContactEmail(email);
        c.setContactPhone(f.getPhone().trim());
                try {
            return colleges.saveAndFlush(c);
        } catch (DataIntegrityViolationException e) {
            String detail = e.getMostSpecificCause().getMessage();
            if (detail != null && detail.toLowerCase().contains("duplicate")) {
                throw new FormException("collegeName", "A college with this name has already applied or is registered.");
            }
            throw new FormException(null, "Database error: " + detail);
        }
    }

    /**
     * Accepts a college: verifies it and creates its single admin account with a generated temporary
     * password (returned so it can be emailed). If the college already has its admin (it was suspended)
     * it is simply re-activated and no new password is created.
     */
    @Transactional
    public AcceptResult acceptCollege(College c) {
        if (c.getAdmin() != null) {
            c.setVerified(true);
            c.setRejected(false);
            colleges.save(c);
            return new AcceptResult(c, c.getAdmin().getName(), c.getAdmin().getEmail(), null);
        }
        String email = cleanEmail(c.getContactEmail());
        if (users.existsByEmailIgnoreCase(email))
            throw new FormException(null, "The contact email " + email + " already belongs to another account.");

        String temp = generatePassword();
        User admin = newUser(c.getContactName(), email, temp, Role.COLLEGE_ADMIN);
        admin.setCollege(c);
        users.save(admin);

        c.setAdmin(admin);
        c.setVerified(true);
        c.setRejected(false);
        colleges.saveAndFlush(c);
        return new AcceptResult(c, admin.getName(), email, temp);
    }

       private static String generatePassword() {
        final String upper = "ABCDEFGHJKLMNPQRSTUVWXYZ", lower = "abcdefghijkmnopqrstuvwxyz";
        final String digits = "23456789", special = "@#$%&*!?";
        final String all = upper + lower + digits + special;
        java.security.SecureRandom rnd = new java.security.SecureRandom();
        java.util.List<Character> chars = new java.util.ArrayList<>();
        chars.add(upper.charAt(rnd.nextInt(upper.length())));
        chars.add(digits.charAt(rnd.nextInt(digits.length())));
        chars.add(special.charAt(rnd.nextInt(special.length())));
        while (chars.size() < 12) chars.add(all.charAt(rnd.nextInt(all.length())));
        java.util.Collections.shuffle(chars, rnd);
        StringBuilder sb = new StringBuilder();
        for (char c : chars) sb.append(c);
        return sb.toString();
    }

    /**
     * Creates a student account. The student must give a college and a roll number that the college admin
     * has put in the roster, and each roll number can be used for exactly one account.
     * {@code byAppAdmin} lets the application admin add a student even if the roll number was not yet listed
     * (the roll number is then added to the roster automatically).
     */
    @Transactional
    public StudentProfile registerStudent(StudentSignupForm f, boolean byAppAdmin) {
        College c = colleges.findById(f.getCollegeId())
                .orElseThrow(() -> new FormException("collegeId", "Select a valid college"));
        if (!c.isVerified()) throw new FormException("collegeId", "This college has not been verified yet");

        String roll = RosterService.normalize(f.getRollNo());
        RosterEntry entry = roster.findByCollegeAndRollNo(c, roll).orElse(null);
                String enteredName = RosterService.cleanName(f.getName());
        if (entry == null) {
            if (!byAppAdmin)
                throw new FormException("rollNo", "This roll number is not in " + c.getName()
                        + "'s student list. Please contact your college placement admin.");
            entry = new RosterEntry();
            entry.setCollege(c);
            entry.setRollNo(roll);
            entry.setStudentName(enteredName);
        } else if (entry.isRegistered()) {
            throw new FormException("rollNo", "An account has already been created for this roll number");
        } else if (!byAppAdmin) {
            if (entry.getStudentName() == null
                    || !RosterService.normalizeName(entry.getStudentName()).equals(RosterService.normalizeName(enteredName))) {
                throw new FormException("name",
                        "This name does not match the college records for this roll number. Enter your name exactly as your college has it.");
            }
        } else if (entry.getStudentName() == null) {
            entry.setStudentName(enteredName);
        }

        String email = cleanEmail(f.getEmail());
        if (users.existsByEmailIgnoreCase(email)) throw new FormException("email", "This email is already registered");

        User u = newUser(f.getName(), email, f.getPassword(), Role.STUDENT);
        u.setCollege(c);
                u.setName(entry.getStudentName());          // use the college's recorded name
        users.save(u);

        StudentProfile p = new StudentProfile();
        p.setUser(u);
        p.setCollege(c);
        p.setRollNo(roll);
        entry.setRegistered(true);
        try {
            roster.save(entry);
            return profiles.saveAndFlush(p);
        } catch (DataIntegrityViolationException e) {
            throw new FormException("rollNo", "An account has already been created for this roll number");
        }
    }

    @Transactional
    public User registerRecruiter(RecruiterSignupForm f) {
        String email = cleanEmail(f.getEmail());
        if (users.existsByEmailIgnoreCase(email)) throw new FormException("email", "This email is already registered");

        List<College> chosen = colleges.findAllById(f.getCollegeIds()).stream().filter(College::isVerified).toList();
        if (chosen.isEmpty()) throw new FormException("collegeIds", "Select at least one verified college");

        User u = newUser(f.getName(), email, f.getPassword(), Role.RECRUITER);
        u.setCompanyName(f.getCompanyName().trim());
        users.save(u);
        requestColleges(u, chosen);
        return u;
    }

    /** Creates PENDING approval requests for colleges the recruiter has not already asked. */
    @Transactional
    public int requestColleges(User recruiter, List<College> chosen) {
        int created = 0;
        for (College c : chosen) {
            if (!c.isVerified() || approvals.findByRecruiterAndCollege(recruiter, c).isPresent()) continue;
            RecruiterApproval ra = new RecruiterApproval();
            ra.setRecruiter(recruiter);
            ra.setCollege(c);
            approvals.save(ra);
            created++;
        }
        return created;
    }

    // ------------------------------------------------------------------ removal (application admin)

    /** Deletes the student's account and applications; the roll number becomes available in the roster again. */
    @Transactional
    public void removeStudent(StudentProfile p) {
        apps.deleteByStudent(p);
        roster.findByCollegeAndRollNo(p.getCollege(), p.getRollNo()).ifPresent(e -> {
            e.setRegistered(false);
            roster.save(e);
        });
        resumes.deleteQuietly(p.getResumeStoredName());
        User u = p.getUser();
        profiles.delete(p);
        users.delete(u);
        users.flush();
    }

    @Transactional
    public void removeRecruiter(User recruiter) {
        for (JobPost j : jobs.findByPostedBy(recruiter)) placement.deleteJob(j);
        approvals.deleteByRecruiter(recruiter);
        users.delete(recruiter);
        users.flush();
    }

    /** Removes the college, its admin, all its students and roster, and the jobs its admin posted. */
    @Transactional
    public void removeCollege(College c) {
        for (StudentProfile p : profiles.findByCollege(c)) removeStudent(p);
        roster.deleteByCollege(c);
        for (JobPost j : jobs.findByCollege(c)) placement.deleteJob(j);
        approvals.deleteByCollege(c);
        User admin = c.getAdmin();
        c.setAdmin(null);
        colleges.saveAndFlush(c);
        if (admin != null) users.delete(admin);
        users.flush();
        colleges.delete(c);
        colleges.flush();
    }

    // ------------------------------------------------------------------ helpers

    private User newUser(String name, String email, String rawPassword, Role role) {
        User u = new User();
        u.setName(name.trim().replaceAll("\\s+", " "));
        u.setEmail(email);
        u.setPassword(encoder.encode(rawPassword));
        u.setRole(role);
        return u;
    }

    private static String cleanEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
