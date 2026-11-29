package com.medicare.ai.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import java.util.List;
import java.util.Map;

@Service
public class GeminiService {
    @Value("${gemini.api-key:}") private String key;
    @Value("${gemini.model:gemini-2.0-flash}") private String model;

    public Map<?, ?> ask(String prompt) {
        if (key == null || key.isBlank()) throw new IllegalStateException("Gemini API key is not configured. Set GEMINI_API_KEY.");
        String url = "https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent";
        Map<String, Object> body = Map.of(
            "systemInstruction", Map.of("parts", List.of(Map.of("text", "You are MediCare AI, a friendly health assistant. Answer in simple English using short sentences and easy words. Keep answers within 5-7 bullet points. Avoid lengthy explanations and complicated medical terms. Give only important information. Never diagnose or prescribe medicines. Advise consulting a doctor when necessary. For emergencies, recommend immediate medical help."))),
            "contents", List.of(Map.of("parts", List.of(Map.of("text", prompt))))
        );
        return RestClient.create().post().uri(url).header("x-goog-api-key", key).body(body).retrieve().body(Map.class);
    }

    public boolean isConfigured() { return key != null && !key.isBlank(); }

    public Map<?, ?> explainReport(String reportText) {
        if (reportText == null || reportText.isBlank() || reportText.length() > 20000)
            throw new IllegalArgumentException("Report text is required and must be under 20,000 characters");
        String instruction = "Explain the following medical report in plain language. Separate: (1) terms explained, (2) values explicitly marked high/low/abnormal in the supplied text, (3) questions to ask a licensed clinician. Do not diagnose, prescribe, infer missing values, or claim that a result is normal unless the report's own reference range supports it. State that this is educational and not a substitute for clinician review. If emergency symptoms are described, advise immediate local emergency care. Report text:\n" + reportText;
        return ask(instruction);
    }
}
