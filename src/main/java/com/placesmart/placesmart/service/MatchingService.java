package com.placesmart.placesmart.service;

import com.placesmart.placesmart.model.JobPost;
import com.placesmart.placesmart.model.StudentProfile;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Score = 65% skill overlap + 25% text similarity (TF cosine) + 10% CGPA.
 */
@Service
public class MatchingService {

    private static final Set<String> STOP = Set.of("the", "and", "for", "with", "you", "are", "will", "our",
            "have", "has", "that", "this", "from", "your", "who", "can", "all", "any", "to", "of", "in", "on",
            "a", "an", "is", "as", "be", "or", "we", "at", "by");

    public static Set<String> parseList(String s) {
        if (s == null || s.isBlank()) return new LinkedHashSet<>();
        return Arrays.stream(s.toLowerCase().split("[,;]"))
                .map(String::trim).filter(x -> !x.isEmpty())
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    public int score(StudentProfile st, JobPost job) {
        Set<String> req = parseList(job.getRequiredSkills());
        Set<String> have = parseList(st.getSkills());
        double skill = req.isEmpty() ? 1.0 : (double) req.stream().filter(have::contains).count() / req.size();

        String jobText = nz(job.getTitle()) + " " + nz(job.getDescription()) + " " + nz(job.getRequiredSkills());
        String resumeText = nz(st.getResumeSummary()) + " " + nz(st.getSkills());
        double text = cosine(tf(jobText), tf(resumeText));

        double acad = st.getCgpa() == null ? 0 : Math.min(1.0, st.getCgpa() / 10.0);
        return (int) Math.round((0.65 * skill + 0.25 * text + 0.10 * acad) * 100);
    }

    public List<String> missingSkills(StudentProfile st, JobPost job) {
        Set<String> have = parseList(st.getSkills());
        return parseList(job.getRequiredSkills()).stream().filter(s -> !have.contains(s)).toList();
    }

    public boolean eligible(StudentProfile st, JobPost job) {
        double min = job.getMinCgpa() == null ? 0 : job.getMinCgpa();
        if (min > 0 && (st.getCgpa() == null || st.getCgpa() < min)) return false;
        Set<String> branches = parseList(job.getAllowedBranches());
        return branches.isEmpty() || (st.getBranch() != null && branches.contains(st.getBranch().trim().toLowerCase()));
    }

    private static String nz(String s) { return s == null ? "" : s; }

    private static Map<String, Integer> tf(String text) {
        Map<String, Integer> m = new HashMap<>();
        for (String t : text.toLowerCase().split("[^a-z0-9+#.]+")) {
            if (t.length() < 2 || STOP.contains(t)) continue;
            m.merge(t, 1, Integer::sum);
        }
        return m;
    }

    private static double cosine(Map<String, Integer> a, Map<String, Integer> b) {
        if (a.isEmpty() || b.isEmpty()) return 0;
        double dot = 0, na = 0, nb = 0;
        for (var e : a.entrySet()) {
            dot += e.getValue() * b.getOrDefault(e.getKey(), 0);
            na += e.getValue() * e.getValue();
        }
        for (int v : b.values()) nb += v * v;
        return dot / (Math.sqrt(na) * Math.sqrt(nb));
    }
}