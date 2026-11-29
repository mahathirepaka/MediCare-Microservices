package com.medicare.queue.controller;

import com.medicare.queue.entity.QueueToken;
import com.medicare.queue.repo.QueueTokenRepository;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.*;

@RestController @RequestMapping("/api/queue")
public class QueueController {
    private final QueueTokenRepository repo;
    public QueueController(QueueTokenRepository repo) { this.repo = repo; }
    public record CreateRequest(String department) {}

    @PostMapping("/tokens") public ResponseEntity<?> create(@RequestBody CreateRequest request,
            @RequestHeader("X-User-Email") String email) {
        if (request.department() == null || request.department().isBlank() || request.department().length() > 100)
            return ResponseEntity.badRequest().body(Map.of("error", "A valid department is required"));
        LocalDate today = LocalDate.now();
        int number = repo.findFirstByDepartmentAndQueueDateOrderByTokenNumberDesc(request.department().trim(), today)
                .map(t -> t.getTokenNumber() + 1).orElse(1);
        QueueToken token = new QueueToken(); token.setPatientId(email); token.setDepartment(request.department().trim());
        token.setQueueDate(today); token.setTokenNumber(number);
        return ResponseEntity.status(201).body(repo.save(token));
    }
    @GetMapping("/tokens/{id}") public ResponseEntity<?> get(@PathVariable Long id,
            @RequestHeader("X-User-Email") String email, @RequestHeader("X-User-Role") String role) {
        return repo.findById(id).filter(t -> t.getPatientId().equalsIgnoreCase(email) || isStaff(role))
          .<ResponseEntity<?>>map(t -> ResponseEntity.ok(Map.of("token", t, "peopleAhead", repo.findByDepartmentAndQueueDateOrderByTokenNumber(t.getDepartment(), t.getQueueDate()).stream().filter(x -> x.getTokenNumber() < t.getTokenNumber() && "WAITING".equals(x.getStatus())).count())))
          .orElse(ResponseEntity.notFound().build());
    }
    @GetMapping("/departments/{department}") public ResponseEntity<?> list(@PathVariable String department, @RequestHeader("X-User-Role") String role) {
        if (!isStaff(role)) return ResponseEntity.status(403).body(Map.of("error", "Staff access required"));
        return ResponseEntity.ok(repo.findByDepartmentAndQueueDateOrderByTokenNumber(department, LocalDate.now()));
    }
    @GetMapping("/my") public List<QueueToken> mine(@RequestHeader("X-User-Email") String email) { return repo.findByPatientIdOrderByCreatedAtDesc(email); }
    @PatchMapping("/tokens/{id}/status") public ResponseEntity<?> status(@PathVariable Long id, @RequestParam String value,
            @RequestHeader("X-User-Role") String role) {
        if (!isStaff(role)) return ResponseEntity.status(403).body(Map.of("error", "Staff access required"));
        if (!Set.of("WAITING", "CALLED", "SKIPPED", "COMPLETED", "CANCELLED").contains(value))
            return ResponseEntity.badRequest().body(Map.of("error", "Invalid status"));
        return repo.findById(id).map(t -> { t.setStatus(value); return ResponseEntity.ok(repo.save(t)); }).orElse(ResponseEntity.notFound().build());
    }
    private boolean isStaff(String role) { return "ADMIN".equalsIgnoreCase(role) || "DOCTOR".equalsIgnoreCase(role); }
}
