package com.placesmart.placesmart.service;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Reads students (roll number + name) from an uploaded CSV / TXT / XLSX / XLS file.
 * If the first row is a header, the columns containing "roll" and "name" are used;
 * otherwise column 1 is the roll number and column 2 is the name.
 */
@Service
public class RosterImportService {
    private static final int MAX_ROWS = 20000;

    public List<RosterService.Row> readStudents(MultipartFile file) {
        if (file == null || file.isEmpty()) throw new FormException("file", "Please choose a CSV or Excel file");
        String name = StringUtils.getFilename(file.getOriginalFilename());
        String ext = name == null || !name.contains(".") ? "" : name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);

        List<List<String>> rows;
        try {
            switch (ext) {
                case "csv", "txt" -> rows = parseCsv(new String(file.getBytes(), StandardCharsets.UTF_8));
                case "xlsx", "xls" -> rows = readExcel(file);
                default -> throw new FormException("file", "Upload a .csv, .xlsx or .xls file");
            }
        } catch (FormException e) {
            throw e;
        } catch (Exception e) {
            throw new FormException("file", "Could not read this file. Make sure it is a valid CSV or Excel file.");
        }
        List<RosterService.Row> students = fromRows(rows);
        if (students.isEmpty()) throw new FormException("file", "No students found in the file");
        if (students.size() > MAX_ROWS) throw new FormException("file", "Too many rows (max " + MAX_ROWS + " per file)");
        if (students.stream().allMatch(s -> s.name().isBlank()))
            throw new FormException("file", "The file needs a Name column next to the Roll No column (example header: Roll No, Name)");
        return students;
    }

    private static List<List<String>> readExcel(MultipartFile file) throws Exception {
        List<List<String>> rows = new ArrayList<>();
        DataFormatter fmt = new DataFormatter();
        try (InputStream in = file.getInputStream(); Workbook wb = WorkbookFactory.create(in)) {
            Sheet sheet = wb.getSheetAt(0);
            for (Row r : sheet) {
                if (rows.size() > MAX_ROWS + 1) break;
                List<String> cells = new ArrayList<>();
                int last = Math.max(r.getLastCellNum(), 0);
                for (int i = 0; i < last; i++) {
                    Cell c = r.getCell(i);
                    cells.add(c == null ? "" : fmt.formatCellValue(c).trim());
                }
                rows.add(cells);
            }
        }
        return rows;
    }

    static List<RosterService.Row> fromRows(List<List<String>> rows) {
        List<RosterService.Row> out = new ArrayList<>();
        if (rows.isEmpty()) return out;
        int rollCol = 0, nameCol = 1, start = 0;
        List<String> header = rows.get(0);
        int r = -1, n = -1;
        for (int i = 0; i < header.size(); i++) {
            String h = header.get(i).toLowerCase(Locale.ROOT).replaceAll("[^a-z]", "");
            if (r < 0 && h.contains("roll")) r = i;
            else if (n < 0 && h.contains("name")) n = i;
        }
        if (r >= 0) {
            rollCol = r;
            nameCol = n;          // -1 when there is no name column
            start = 1;
        }
        for (int i = start; i < rows.size(); i++) {
            List<String> row = rows.get(i);
            String roll = cell(row, rollCol);
            String name = cell(row, nameCol);
            if (roll.isBlank() && name.isBlank()) continue;
            out.add(new RosterService.Row(roll, name));
        }
        return out;
    }

    private static String cell(List<String> row, int i) {
        return i >= 0 && i < row.size() ? row.get(i).trim() : "";
    }

    /** Small CSV reader: handles quotes, and comma / semicolon / tab separators. */
    static List<List<String>> parseCsv(String text) {
        List<List<String>> rows = new ArrayList<>();
        if (text.startsWith("\uFEFF")) text = text.substring(1);
        for (String line : text.split("\\r?\\n")) {
            if (line.isBlank()) continue;
            List<String> cells = new ArrayList<>();
            StringBuilder cur = new StringBuilder();
            boolean quoted = false;
            for (int i = 0; i < line.length(); i++) {
                char ch = line.charAt(i);
                if (quoted) {
                    if (ch == '"') {
                        if (i + 1 < line.length() && line.charAt(i + 1) == '"') { cur.append('"'); i++; }
                        else quoted = false;
                    } else cur.append(ch);
                } else if (ch == '"') {
                    quoted = true;
                } else if (ch == ',' || ch == ';' || ch == '\t') {
                    cells.add(cur.toString().trim());
                    cur.setLength(0);
                } else cur.append(ch);
            }
            cells.add(cur.toString().trim());
            rows.add(cells);
            if (rows.size() > MAX_ROWS + 1) break;
        }
        return rows;
    }
}