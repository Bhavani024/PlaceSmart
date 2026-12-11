package com.placesmart.placesmart.service;

import com.placesmart.placesmart.dto.JobForm;
import com.placesmart.placesmart.repository.JobPostRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads a job description file (PDF / DOCX / TXT) and pre-fills only the description and the
 * required skills of a JobForm. Everything else is entered by the person posting the job.
 */
@Service
@RequiredArgsConstructor
public class JobFileService {
    private final ResumeService resumes;
    private final SkillExtractor extractor;
    private final JobPostRepository jobs;

    public JobForm draft(MultipartFile file) {
        String text = resumes.readText(file, "file");
        return parse(text, extractor, SkillExtractor.splitAll(jobs.findAllRequiredSkills()));
    }

    static JobForm parse(String text, SkillExtractor extractor, Collection<String> knownSkills) {
        String t = text.replace('\r', '\n').replaceAll("[ \\t]+", " ").replaceAll("\\n{3,}", "\n\n").trim();
        if (t.length() < 20) throw new FormException("file", "The file has too little text to use as a job description");

        JobForm f = new JobForm();
        f.setDescription(t.length() > 5000 ? t.substring(0, 5000).trim() : t);
        f.setRequiredSkills(skills(t, extractor, knownSkills));
        return f;
    }

    private static String skills(String text, SkillExtractor extractor, Collection<String> known) {
        Set<String> out = new LinkedHashSet<>();

        // a line such as "Required Skills: Java, Spring Boot, SQL" is used first
        Matcher m = Pattern.compile(
                "(?im)^[\\s\\-\\u2022*]*(?:required skills|skills required|key skills|technical skills|skills|tech stack|technologies)\\s*[:\\-\\u2013]\\s*(.+)$")
                .matcher(text);
        if (m.find()) {
            for (String s : m.group(1).split("[,;/|]")) {
                String k = s.trim().toLowerCase(Locale.ROOT);
                if (k.length() >= 2 && k.length() <= 40) out.add(k);
            }
        }
        // then every known skill mentioned anywhere in the text
        out.addAll(extractor.extract(text, known));

        StringBuilder sb = new StringBuilder();
        for (String s : out) {
            if (sb.length() + s.length() + 2 > 500) break;
            if (sb.length() > 0) sb.append(", ");
            sb.append(s);
        }
        return sb.toString();
    }
}