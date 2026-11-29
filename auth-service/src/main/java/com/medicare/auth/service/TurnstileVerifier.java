package com.medicare.auth.service;

import com.medicare.auth.exception.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import java.util.Map;

@Component
public class TurnstileVerifier {
    @Value("${turnstile.enabled:false}") private boolean enabled;
    @Value("${turnstile.secret-key:}") private String secret;
    private final RestClient client = RestClient.create();

    public void verify(String token) {
        if (!enabled) return; // local-only development mode; enable in production
        if (secret == null || secret.isBlank() || token == null || token.isBlank())
            throw new ApiException("Complete the CAPTCHA challenge", HttpStatus.BAD_REQUEST);
        try {
            LinkedMultiValueMap<String,String> form = new LinkedMultiValueMap<>();
            form.add("secret", secret); form.add("response", token);
            Map<?,?> result = client.post().uri("https://challenges.cloudflare.com/turnstile/v0/siteverify")
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).retrieve().body(Map.class);
            if (result == null || !Boolean.TRUE.equals(result.get("success")))
                throw new ApiException("CAPTCHA verification failed. Please try again.", HttpStatus.BAD_REQUEST);
        } catch (ApiException e) { throw e; }
        catch (Exception e) { throw new ApiException("CAPTCHA verification service is unavailable", HttpStatus.SERVICE_UNAVAILABLE); }
    }
}
