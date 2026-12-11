package com.placesmart.placesmart.service;

import com.placesmart.placesmart.model.College;
import com.placesmart.placesmart.model.RosterEntry;
import com.placesmart.placesmart.repository.RosterRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.regex.Pattern;

/** The list of students (roll number + name) a college admin has allowed to create accounts. */
@Service
@RequiredArgsConstructor
public class RosterService {
    private static final Pattern VALID_ROLL = Pattern.compile("^[A-Z0-9][A-Z0-9/_.-]{1,29}$");
    private static final Pattern VALID_NAME = Pattern.compile("^\\p{L}[\\p{L} .'-]{1,79}$");

    private final RosterRepository roster;

    public record Row(String rollNo, String name) {}
    public record AddResult(int added, List<String> duplicates, List<String> invalid) {}

    public static String normalize(String rollNo) {
        return rollNo == null ? "" : rollNo.trim().toUpperCase(Locale.ROOT);
    }

    /** Name as stored: trimmed, single spaces. */
    public static String cleanName(String name) {
        return name == null ? "" : name.trim().replaceAll("\\s+", " ");
    }

    /** Name for comparing: ignores capitals and extra spaces. */
    public static String normalizeName(String name) {
        return cleanName(name).toLowerCase(Locale.ROOT);
    }

    /** Pasted text: one student per line, "rollno, name" (comma, semicolon, tab or a space between them). */
    public static List<Row> parseLines(String raw) {
        List<Row> rows = new ArrayList<>();
        for (String line : raw.split("\\r?\\n")) {
            if (line.isBlank()) continue;
            String[] p = line.trim().split("[,;\\t]", 2);
            if (p.length < 2) p = line.trim().split("\\s+", 2);
            rows.add(new Row(p[0].trim(), p.length > 1 ? p[1].trim() : ""));
        }
        return rows;
    }

    @Transactional
    public AddResult addRows(College college, Collection<Row> rows) {
        Map<String, String> unique = new LinkedHashMap<>();
        List<String> invalid = new ArrayList<>();
        for (Row r : rows) {
            String roll = normalize(r.rollNo());
            String name = cleanName(r.name());
            if (roll.isEmpty() && name.isEmpty()) continue;
            if (!VALID_ROLL.matcher(roll).matches() || !VALID_NAME.matcher(name).matches()) {
                String label = roll.isEmpty() ? "(blank)" : roll;
                if (!invalid.contains(label)) invalid.add(label);
                continue;
            }
            unique.putIfAbsent(roll, name);
        }
        int added = 0;
        List<String> duplicates = new ArrayList<>();
        for (Map.Entry<String, String> e : unique.entrySet()) {
            if (roster.existsByCollegeAndRollNo(college, e.getKey())) {
                duplicates.add(e.getKey());
                continue;
            }
            RosterEntry entry = new RosterEntry();
            entry.setCollege(college);
            entry.setRollNo(e.getKey());
            entry.setStudentName(e.getValue());
            roster.save(entry);
            added++;
        }
        return new AddResult(added, duplicates, invalid);
    }

    /** Removes a roll number that nobody has signed up with yet. */
    @Transactional
    public void remove(College college, Long entryId) {
        RosterEntry e = roster.findById(entryId).orElseThrow(() -> new NoSuchElementException("Roll number not found"));
        if (!e.getCollege().getId().equals(college.getId())) throw new SecurityException("Not your college");
        if (e.isRegistered()) throw new IllegalStateException("A student has already registered with this roll number");
        roster.delete(e);
    }

    /** Drops a roll number from the list entirely (used after a student is deleted). */
    @Transactional
    public void deleteByRoll(College college, String rollNo) {
        roster.findByCollegeAndRollNo(college, normalize(rollNo)).ifPresent(roster::delete);
    }
}