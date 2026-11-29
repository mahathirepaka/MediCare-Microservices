package com.medicare.auth.controller;

import com.medicare.auth.dto.AuthResponse;
import com.medicare.auth.dto.LoginRequest;
import com.medicare.auth.dto.RefreshRequest;
import com.medicare.auth.dto.RegisterRequest;
import com.medicare.auth.service.AuthService;
import com.medicare.auth.service.TurnstileVerifier;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final TurnstileVerifier turnstileVerifier;

    public AuthController(AuthService authService, TurnstileVerifier turnstileVerifier) {
        this.authService = authService;
        this.turnstileVerifier = turnstileVerifier;
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        turnstileVerifier.verify(request.getTurnstileToken());
        return ResponseEntity.ok(authService.register(request));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        turnstileVerifier.verify(request.getTurnstileToken());
        return ResponseEntity.ok(authService.login(request));
    }

    /** Swaps a valid refresh token for a fresh access token, with no re-login. */
    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(@Valid @RequestBody RefreshRequest request) {
        return ResponseEntity.ok(authService.refresh(request));
    }
}
