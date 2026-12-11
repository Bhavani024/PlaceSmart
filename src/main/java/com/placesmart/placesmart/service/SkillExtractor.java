package com.placesmart.placesmart.service;

import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Pattern;

/**
 * Finds skills mentioned in free text (a resume). Uses a built-in dictionary of common technical
 * skills (with aliases) plus any extra skill names supplied by the caller - typically the skills
 * that posted jobs ask for - so anything a job requires can be recognised in a resume.
 */
@Component
public class SkillExtractor {

    /** canonical|alias|alias ... (all lower-case). */
    private static final String[] DICTIONARY = {
        // languages
        "java", "javascript|js|ecmascript", "typescript|ts", "python", "c++|cpp", "c#|csharp", "c programming|c language",
        "golang", "rust", "kotlin", "swift", "php", "ruby", "scala", "dart", "matlab", "r programming", "perl",
        "bash|shell scripting", "sql", "plsql|pl/sql", "html|html5", "css|css3", "sass|scss",
        // frameworks / libraries
        "spring boot|springboot", "spring", "spring mvc", "spring security", "hibernate", "jpa", "junit", "maven", "gradle",
        "react|react.js|reactjs", "react native", "angular|angularjs", "vue|vue.js|vuejs", "next.js|nextjs", "redux",
        "node.js|nodejs|node js", "express|express.js|expressjs", "nestjs", "django", "flask", "fastapi",
        ".net|dotnet|asp.net", "laravel", "bootstrap", "tailwind|tailwind css", "jquery", "flutter", "android", "ios",
        "thymeleaf", "jsp", "servlets", "rest api|restful|rest apis", "graphql", "microservices", "kafka", "rabbitmq",
        // data / ml
        "mysql", "postgresql|postgres", "mongodb|mongo", "oracle", "sqlite", "redis", "cassandra", "elasticsearch",
        "firebase", "dynamodb", "pandas", "numpy", "scikit-learn|sklearn", "tensorflow", "pytorch", "keras", "opencv",
        "machine learning|ml", "deep learning", "nlp|natural language processing", "data analysis", "data science",
        "data structures", "algorithms", "power bi|powerbi", "tableau", "excel", "hadoop", "spark|apache spark",
        "etl", "data warehousing", "statistics",
        // devops / cloud / tools
        "git", "github", "gitlab", "docker", "kubernetes|k8s", "jenkins", "ci/cd|cicd", "terraform", "ansible",
        "aws|amazon web services", "azure", "gcp|google cloud", "linux", "nginx", "devops", "selenium", "postman",
        "jira", "agile", "scrum", "figma",
        // cs fundamentals / other
        "oop|object oriented programming|object-oriented programming", "operating systems", "computer networks|networking",
        "dbms", "cyber security|cybersecurity", "blockchain", "iot|internet of things", "embedded systems", "vlsi",
        "autocad", "solidworks", "plc", "sap", "salesforce", "web development", "full stack|full-stack|fullstack",
        "software testing", "manual testing", "automation testing", "unit testing", "ui/ux|ux design", "photoshop",
        "communication", "leadership", "problem solving", "teamwork"
    };

    private record Term(String canonical, Pattern pattern) {}

    private static final List<Term> BUILT_IN = new ArrayList<>();
    static {
        for (String line : DICTIONARY) {
            String[] parts = line.split("\\|");
            String canonical = parts[0];
            for (String p : parts) BUILT_IN.add(new Term(canonical, compile(p)));
        }
    }

    private static Pattern compile(String term) {
        String[] words = term.trim().toLowerCase().split("[\\s]+");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < words.length; i++) {
            if (i > 0) sb.append("[\\s-]+");
            sb.append(Pattern.quote(words[i]));
        }
        // a skill must not be glued to other letters/digits/+/# (so "java" does not match "javascript")
        return Pattern.compile("(?<![a-z0-9+#.])" + sb + "(?![a-z0-9+#])");
    }

    /** @return canonical lower-case skills found in the text, dictionary order first, then extras. */
    public Set<String> extract(String text, Collection<String> extraSkills) {
        Set<String> found = new LinkedHashSet<>();
        if (text == null || text.isBlank()) return found;
        String hay = text.toLowerCase();

        for (Term t : BUILT_IN) {
            if (!found.contains(t.canonical()) && t.pattern().matcher(hay).find()) found.add(t.canonical());
        }
        if (extraSkills != null) {
            for (String s : extraSkills) {
                if (s == null) continue;
                String skill = s.trim().toLowerCase();
                if (skill.length() < 2 || skill.length() > 40 || found.contains(skill)) continue;
                if (compile(skill).matcher(hay).find()) found.add(skill);
            }
        }
        return found;
    }

    /** Splits "java, spring; sql" style skill lists coming from job postings into single skills. */
    public static Set<String> splitAll(Collection<String> skillLists) {
        Set<String> out = new LinkedHashSet<>();
        if (skillLists == null) return out;
        for (String list : skillLists) {
            if (list == null) continue;
            for (String s : list.toLowerCase().split("[,;]")) {
                String t = s.trim();
                if (!t.isEmpty()) out.add(t);
            }
        }
        return out;
    }
}
