package com.placesmart.placesmart.service;

import com.placesmart.placesmart.model.JobPost;
import com.placesmart.placesmart.model.StudentProfile;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Match score = 65% skill overlap + 25% text similarity (TF cosine) + 10% CGPA,
 * and the single place where "can this student apply to this job?" is decided.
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

    /** Merge a comma separated skill string with extra skills; result is lower-case, de-duplicated. */
    public static String mergeSkills(String existing, Collection<String> extra) {
        Set<String> all = parseList(existing);
        if (extra != null) for (String e : extra) if (e != null && !e.isBlank()) all.add(e.trim().toLowerCase());
        // the skills column holds 500 characters; never overflow it
        StringBuilder sb = new StringBuilder();
        for (String s : all) {
            int needed = (sb.length() == 0 ? 0 : 2) + s.length();
            if (sb.length() + needed > 500) break;
            if (sb.length() > 0) sb.append(", ");
            sb.append(s);
        }
        return sb.toString();
    }

    public int score(StudentProfile st, JobPost job) {
        Set<String> req = parseList(job.getRequiredSkills());
        Set<String> have = parseList(st.getSkills());
        double skill = req.isEmpty() ? 1.0 : (double) req.stream().filter(have::contains).count() / req.size();

        String jobText = nz(job.getTitle()) + " " + nz(job.getDescription()) + " " + nz(job.getRequiredSkills());
        String resumeText = nz(st.getResumeText()) + " " + nz(st.getResumeSummary()) + " " + nz(st.getSkills());
        double text = cosine(tf(jobText), tf(resumeText));

        double acad = st.getCgpa() == null ? 0 : Math.min(1.0, st.getCgpa() / 10.0);
        return (int) Math.round((0.65 * skill + 0.25 * text + 0.10 * acad) * 100);
    }

    public List<String> missingSkills(StudentProfile st, JobPost job) {
        Set<String> have = parseList(st.getSkills());
        return parseList(job.getRequiredSkills()).stream().filter(s -> !have.contains(s)).toList();
    }

    /**
     * Every reason this student may not apply to this job (empty list = allowed):
     *  - already placed at a higher package than this job pays
     *  - CGPA below the job's minimum
     *  - more backlogs than the job allows
     *  - branch not in the allowed list
     */
    public List<String> blockers(StudentProfile st, JobPost job) {
        List<String> out = new ArrayList<>();

        if (st.isPlaced() && st.getPlacedSalaryLpa() != null) {
            double jobSalary = job.getSalaryLpa() == null ? 0 : job.getSalaryLpa();
            if (jobSalary <= st.getPlacedSalaryLpa() + 1e-9) {
                out.add(String.format(Locale.ROOT,
                        "You are already placed at %.2f LPA, so you can only apply to jobs paying more than %.2f LPA (this job pays %.2f LPA).",
                        st.getPlacedSalaryLpa(), st.getPlacedSalaryLpa(), jobSalary));
            }
        }

        double minCgpa = job.getMinCgpa() == null ? 0 : job.getMinCgpa();
        if (minCgpa > 0) {
            if (st.getCgpa() == null) {
                out.add("Add your CGPA to your profile - this job needs at least " + fmt(minCgpa) + ".");
            } else if (st.getCgpa() < minCgpa) {
                out.add("Minimum CGPA required is " + fmt(minCgpa) + " (yours is " + fmt(st.getCgpa()) + ").");
            }
        }

        if (job.getMaxBacklogs() != null) {
            if (st.getBacklogs() == null) {
                out.add("Add your number of backlogs to your profile - this job allows at most " + job.getMaxBacklogs() + ".");
            } else if (st.getBacklogs() > job.getMaxBacklogs()) {
                out.add("This job allows at most " + job.getMaxBacklogs() + " backlog(s) (you have " + st.getBacklogs() + ").");
            }
        }

        Set<String> branches = parseList(job.getAllowedBranches());
        if (!branches.isEmpty()) {
            String b = st.getBranch() == null ? "" : st.getBranch().trim().toLowerCase();
            if (!branches.contains(b)) {
                out.add("Open only to these branches: " + String.join(", ", branches).toUpperCase() + ".");
            }
        }
        return out;
    }

    public boolean eligible(StudentProfile st, JobPost job) {
        return blockers(st, job).isEmpty();
    }

    private static String fmt(double d) { return String.format(Locale.ROOT, "%.2f", d); }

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
        if (na == 0 || nb == 0) return 0;
        return dot / (Math.sqrt(na) * Math.sqrt(nb));
    }
}
