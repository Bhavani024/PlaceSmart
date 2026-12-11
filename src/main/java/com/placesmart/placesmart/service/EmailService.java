package com.placesmart.placesmart.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/**
 * Sends the login details to a newly accepted college. Email only works once SMTP is configured in
 * application.properties (spring.mail.*); otherwise this returns false and the caller shows the
 * details to the application admin so they can pass them on.
 */
@Service
public class EmailService {
    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final ObjectProvider<JavaMailSender> sender;
    private final String from;
    private final String appUrl;

    public EmailService(ObjectProvider<JavaMailSender> sender,
                        @Value("${placesmart.mail.from:no-reply@placesmart.local}") String from,
                        @Value("${placesmart.app.url:http://localhost:8080}") String appUrl) {
        this.sender = sender;
        this.from = from;
        this.appUrl = appUrl;
    }

    /** @return true if the email was handed to the mail server. */
    public boolean sendCollegeAccepted(String to, String adminName, String collegeName, String tempPassword) {
        JavaMailSender s = sender.getIfAvailable();
        if (s == null) return false;
        try {
            SimpleMailMessage m = new SimpleMailMessage();
            m.setFrom(from);
            m.setTo(to);
            m.setSubject("Your college is approved on PlaceSmart");
            m.setText("Hello " + adminName + ",\n\n"
                    + collegeName + " has been approved on PlaceSmart. You are the admin for your college.\n\n"
                    + "Login page: " + appUrl + "/login\n"
                    + "Email: " + to + "\n"
                    + "Temporary password: " + tempPassword + "\n\n"
                    + "Please log in and change your password (Account menu), then add your students' roll numbers.\n\n"
                    + "- PlaceSmart");
            s.send(m);
            return true;
        } catch (Exception e) {
            log.warn("Could not send email to {}: {}", to, e.getMessage());
            return false;
        }
    }
           /** Emails a password-reset link. With no SMTP configured the link is printed in the console instead. */
    public boolean sendPasswordReset(String to, String name, String link, long validMinutes) {
        JavaMailSender s = sender.getIfAvailable();
        if (s == null) {
            log.info("Email is not configured. Password reset link for {}: {}", to, link);
            return false;
        }
        try {
            SimpleMailMessage m = new SimpleMailMessage();
            m.setFrom(from);
            m.setTo(to);
            m.setSubject("Reset your PlaceSmart password");
            m.setText("Hello " + name + ",\n\nWe received a request to reset your password. Open this link to choose a new one "
                    + "(valid for " + validMinutes + " minutes):\n\n" + link
                    + "\n\nIf you did not ask for this, ignore this email - your password stays the same.\n\n- PlaceSmart");
            s.send(m);
            return true;
        } catch (Exception e) {
            log.error("Could not send reset email to " + to, e);
            return false;
        }
    }
}
