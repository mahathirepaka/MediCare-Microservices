package com.medicare.ai.controller;

import com.medicare.ai.service.GeminiService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/ai")
public class AiController {
    private final GeminiService service;
    public AiController(GeminiService service) { this.service = service; }
    public record ChatRequest(String message) {}
    public record ReportRequest(String reportText) {}

    @PostMapping("/chat") public ResponseEntity<?> chat(@RequestBody ChatRequest request) {
        if (request.message() == null || request.message().isBlank() || request.message().length() > 8000)
            return ResponseEntity.badRequest().body(Map.of("error", "Message is required and must be under 8,000 characters"));
        return invoke(() -> service.ask(request.message()));
    }
    @PostMapping("/explain-report") public ResponseEntity<?> explainReport(@RequestBody ReportRequest request) {
        if (request.reportText() == null || request.reportText().isBlank() || request.reportText().length() > 20000)
            return ResponseEntity.badRequest().body(Map.of("error", "Report text is required and must be under 20,000 characters"));
        return invoke(() -> service.explainReport(request.reportText()));
    }
    @GetMapping("/health") public Map<String,Object> health() { return Map.of("status", service.isConfigured() ? "ready" : "configuration_required", "provider", "Gemini", "apiKeyConfigured", service.isConfigured()); }
    private ResponseEntity<?> invoke(java.util.concurrent.Callable<?> action) {
        try { return ResponseEntity.ok(action.call()); }
        catch (IllegalStateException e) { return ResponseEntity.status(503).body(Map.of("error", e.getMessage())); }
        catch (IllegalArgumentException e) { return ResponseEntity.badRequest().body(Map.of("error", e.getMessage())); }
        catch (Exception e) { return ResponseEntity.status(502).body(Map.of("error", "AI provider request failed")); }
    }
}
