package com.medicare.records.controller;

import com.medicare.records.entity.MedicalRecord;
import com.medicare.records.repo.MedicalRecordRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.nio.file.*;
import java.util.*;

@RestController
@RequestMapping("/api/records")
public class MedicalRecordController {
    private final MedicalRecordRepository repo;
    private final Path root;
    private final long maxBytes;

    public MedicalRecordController(MedicalRecordRepository repo,
            @Value("${records.storage-path:./data/medical-records}") String path,
            @Value("${records.max-file-bytes:10485760}") long maxBytes) {
        this.repo = repo;
        this.root = Paths.get(path).toAbsolutePath().normalize();
        this.maxBytes = maxBytes;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> upload(@RequestParam("file") MultipartFile file,
                                    @RequestHeader("X-User-Email") String email) {
        if (file.isEmpty() || file.getSize() > maxBytes)
            return ResponseEntity.badRequest().body(Map.of("error", "File is empty or exceeds the configured size limit"));
        String type = Optional.ofNullable(file.getContentType()).orElse("application/octet-stream");
        if (!Set.of("application/pdf", "image/jpeg", "image/png", "text/plain").contains(type))
            return ResponseEntity.badRequest().body(Map.of("error", "Only PDF, JPEG, PNG and TXT files are accepted"));
        try {
            Files.createDirectories(root);
            String stored = UUID.randomUUID().toString();
            Path target = root.resolve(stored).normalize();
            if (!target.startsWith(root)) return ResponseEntity.badRequest().build();
            file.transferTo(target);
            MedicalRecord record = new MedicalRecord();
            record.setOwnerEmail(email);
            record.setOriginalName(Optional.ofNullable(file.getOriginalFilename()).orElse("upload").replaceAll("[\\r\\n]", "_"));
            record.setStoredName(stored);
            record.setContentType(type);
            record.setSizeBytes(file.getSize());
            return ResponseEntity.status(HttpStatus.CREATED).body(repo.save(record));
        } catch (Exception ex) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("error", "Unable to store medical record"));
        }
    }

    @GetMapping
    public List<MedicalRecord> mine(@RequestHeader("X-User-Email") String email) {
        return repo.findByOwnerEmailOrderByUploadedAtDesc(email);
    }

    @GetMapping("/{id}/download")
    public ResponseEntity<?> download(@PathVariable Long id,
            @RequestHeader("X-User-Email") String email, @RequestHeader("X-User-Role") String role) {
        Optional<MedicalRecord> found = repo.findById(id).filter(r -> ownsOrAdmin(r, email, role));
        if (found.isEmpty()) return ResponseEntity.notFound().build();
        MedicalRecord record = found.get();
        Path file = root.resolve(record.getStoredName()).normalize();
        if (!file.startsWith(root) || !Files.exists(file)) return ResponseEntity.notFound().build();
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(record.getContentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(record.getOriginalName()).build().toString())
                .body(new FileSystemResource(file));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> delete(@PathVariable Long id,
            @RequestHeader("X-User-Email") String email, @RequestHeader("X-User-Role") String role) {
        Optional<MedicalRecord> found = repo.findById(id).filter(r -> ownsOrAdmin(r, email, role));
        if (found.isEmpty()) return ResponseEntity.notFound().build();
        MedicalRecord record = found.get();
        try {
            Path file = root.resolve(record.getStoredName()).normalize();
            if (file.startsWith(root)) Files.deleteIfExists(file);
            repo.delete(record);
            return ResponseEntity.noContent().build();
        } catch (Exception ex) {
            return ResponseEntity.internalServerError().body(Map.of("error", "Unable to delete medical record"));
        }
    }

    private boolean ownsOrAdmin(MedicalRecord record, String email, String role) {
        return record.getOwnerEmail().equalsIgnoreCase(email) || "ADMIN".equalsIgnoreCase(role);
    }
}
