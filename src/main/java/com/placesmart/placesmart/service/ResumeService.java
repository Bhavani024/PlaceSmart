package com.placesmart.placesmart.service;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Saves uploaded resumes on disk and pulls the plain text out of them (PDF, DOCX or TXT). */
@Service
public class ResumeService {

    public static final long MAX_BYTES = 5L * 1024 * 1024;
    private static final int MAX_TEXT_CHARS = 15000;      // fits the TEXT column even with multi-byte chars
    private static final long MAX_XML_BYTES = 20L * 1024 * 1024;

    public record StoredResume(String originalName, String storedName, String text) {}

    private final Path dir;

    public ResumeService(@Value("${placesmart.resume.dir:uploads/resumes}") String resumeDir) {
        this.dir = Paths.get(resumeDir).toAbsolutePath().normalize();
    }

    /** Validates, stores and reads a resume. Throws FormException (field "resume") when it is not acceptable. */
    public StoredResume store(MultipartFile file, Long studentId) {
        if (file == null || file.isEmpty()) throw new FormException("resume", "Please choose a resume file");
        if (file.getSize() > MAX_BYTES) throw new FormException("resume", "Resume must be 5 MB or smaller");

        String original = StringUtils.getFilename(file.getOriginalFilename());
        if (original == null || original.isBlank()) original = "resume";
        String ext = extension(original);
        if (!ext.equals("pdf") && !ext.equals("docx") && !ext.equals("txt"))
            throw new FormException("resume", "Only PDF, DOCX or TXT resumes are accepted");

        byte[] data;
        try {
            data = file.getBytes();
        } catch (IOException e) {
            throw new FormException("resume", "Could not read the uploaded file");
        }
        if (!looksLike(ext, data)) throw new FormException("resume", "The file content does not match its ." + ext + " extension");

        String text = extractText(ext, data);
        if (text.isBlank())
            throw new FormException("resume", "No readable text found in this resume (scanned images are not supported). Upload a text-based PDF or DOCX.");

        String stored = "student-" + studentId + "-" + UUID.randomUUID() + "." + ext;
        try {
            Files.createDirectories(dir);
            Files.write(dir.resolve(stored), data);
        } catch (IOException e) {
            throw new FormException("resume", "Could not save the resume, please try again");
        }
        return new StoredResume(original, stored, text);
    }
        /** Reads the text of an uploaded PDF / DOCX / TXT without saving it (used for job description files). */
    public String readText(MultipartFile file, String field) {
        if (file == null || file.isEmpty()) throw new FormException(field, "Please choose a file");
        if (file.getSize() > MAX_BYTES) throw new FormException(field, "File must be 5 MB or smaller");
        String original = StringUtils.getFilename(file.getOriginalFilename());
        String ext = original == null ? "" : extension(original);
        if (!ext.equals("pdf") && !ext.equals("docx") && !ext.equals("txt"))
            throw new FormException(field, "Only PDF, DOCX or TXT files are accepted");
        byte[] data;
        try {
            data = file.getBytes();
        } catch (IOException e) {
            throw new FormException(field, "Could not read the uploaded file");
        }
        if (!looksLike(ext, data)) throw new FormException(field, "The file content does not match its ." + ext + " extension");
        String text = extractText(ext, data);
        if (text.isBlank())
            throw new FormException(field, "No readable text found (scanned images are not supported). Upload a text-based PDF or DOCX.");
        return text;
    }
    public byte[] read(String storedName) throws IOException {
        Path p = dir.resolve(storedName).normalize();
        if (!p.startsWith(dir)) throw new IOException("Invalid path");     // path traversal guard
        return Files.readAllBytes(p);
    }

    /** Builds a file-download response for a stored resume (404 if it is missing). */
    public ResponseEntity<byte[]> download(String storedName, String originalName) {
        if (storedName == null || storedName.isBlank()) return ResponseEntity.notFound().build();
        String fileName = originalName == null || originalName.isBlank() ? "resume" : originalName;
        try {
            byte[] data = read(storedName);
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION,
                            ContentDisposition.attachment().filename(fileName, StandardCharsets.UTF_8).build().toString())
                    .contentType(MediaType.parseMediaType(contentTypeFor(fileName)))
                    .body(data);
        } catch (IOException e) {
            return ResponseEntity.notFound().build();
        }
    }

    public void deleteQuietly(String storedName) {
        if (storedName == null || storedName.isBlank()) return;
        try {
            Path p = dir.resolve(storedName).normalize();
            if (p.startsWith(dir)) Files.deleteIfExists(p);
        } catch (IOException ignored) { }
    }

    public static String contentTypeFor(String fileName) {
        return switch (extension(fileName)) {
            case "pdf" -> "application/pdf";
            case "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
            default -> "text/plain";
        };
    }

    // ---------------------------------------------------------------- text extraction

    static String extractText(String ext, byte[] data) {
        String text;
        try {
            text = switch (ext) {
                case "pdf" -> pdfText(data);
                case "docx" -> docxText(data);
                default -> new String(data, StandardCharsets.UTF_8);
            };
        } catch (Exception e) {
            return "";
        }
        text = text.replace('\u0000', ' ').replaceAll("[ \\t]+", " ").replaceAll("\\n{3,}", "\n\n").trim();
        return text.length() > MAX_TEXT_CHARS ? text.substring(0, MAX_TEXT_CHARS) : text;
    }

    private static String pdfText(byte[] data) throws IOException {
        try (PDDocument doc = Loader.loadPDF(data)) {
            return new PDFTextStripper().getText(doc);
        }
    }

    private static String docxText(byte[] data) throws IOException {
        try (ZipInputStream zin = new ZipInputStream(new ByteArrayInputStream(data))) {
            ZipEntry e;
            while ((e = zin.getNextEntry()) != null) {
                if (e.getName().equals("word/document.xml")) {
                    String xml = new String(readLimited(zin), StandardCharsets.UTF_8);
                    xml = xml.replaceAll("</w:p>", "\n").replaceAll("<w:tab/>", " ").replaceAll("<w:br/>", "\n");
                    xml = xml.replaceAll("<[^>]+>", "");
                    return xml.replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
                              .replace("&quot;", "\"").replace("&apos;", "'");
                }
            }
        }
        return "";
    }

    private static byte[] readLimited(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        long total = 0;
        int n;
        while ((n = in.read(buf)) > 0) {
            total += n;
            if (total > MAX_XML_BYTES) throw new IOException("Document too large");   // zip-bomb guard
            out.write(buf, 0, n);
        }
        return out.toByteArray();
    }

    private static boolean looksLike(String ext, byte[] d) {
        return switch (ext) {
            case "pdf" -> d.length > 4 && d[0] == '%' && d[1] == 'P' && d[2] == 'D' && d[3] == 'F';
            case "docx" -> d.length > 4 && d[0] == 'P' && d[1] == 'K';
            default -> true;
        };
    }

    private static String extension(String name) {
        int i = name.lastIndexOf('.');
        return i < 0 ? "" : name.substring(i + 1).toLowerCase(Locale.ROOT);
    }
}
