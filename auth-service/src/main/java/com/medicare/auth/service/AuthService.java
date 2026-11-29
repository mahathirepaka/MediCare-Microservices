package com.medicare.auth.service;

import com.medicare.auth.dto.AuthResponse;
import com.medicare.auth.dto.LoginRequest;
import com.medicare.auth.dto.RefreshRequest;
import com.medicare.auth.dto.RegisterRequest;
import com.medicare.auth.entity.Role;
import com.medicare.auth.entity.User;
import com.medicare.auth.exception.ApiException;
import com.medicare.auth.repository.UserRepository;
import com.medicare.auth.security.JwtService;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final int maxFailedAttempts;
    private final long lockDurationMinutes;

    public AuthService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService,
                       @Value("${account.max-failed-attempts}") int maxFailedAttempts,
                       @Value("${account.lock-duration-minutes}") long lockDurationMinutes) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.maxFailedAttempts = maxFailedAttempts;
        this.lockDurationMinutes = lockDurationMinutes;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {

        if (userRepository.existsByEmail(request.getEmail())) {
            throw new ApiException("That email is already registered", HttpStatus.CONFLICT);
        }

        // Public self-registration is restricted to PATIENT. Admin/Doctor accounts
        // must be provisioned through a separately controlled process.
        Role role = Role.PATIENT;

        User user = new User();
        user.setFullName(request.getFullName());
        user.setEmail(request.getEmail().trim().toLowerCase());
        // Store the BCrypt hash, never the password itself.
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setRole(role);

        return issueTokens(userRepository.save(user));
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {

        User user = userRepository.findByEmail(request.getEmail().trim().toLowerCase())
                .orElseThrow(() -> new ApiException("Invalid email or password", HttpStatus.UNAUTHORIZED));

        // Locked accounts are refused before the password is even checked.
        if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(LocalDateTime.now())) {
            throw new ApiException(
                    "Account locked after too many failed attempts. Try again after " + user.getLockedUntil(),
                    HttpStatus.LOCKED);
        }

        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            recordFailedAttempt(user);
            // Deliberately vague: saying "wrong password" would confirm the email exists.
            throw new ApiException("Invalid email or password", HttpStatus.UNAUTHORIZED);
        }

        // A good login clears the counter and any expired lock.
        user.setFailedAttempts(0);
        user.setLockedUntil(null);
        userRepository.save(user);

        return issueTokens(user);
    }

    @Transactional(readOnly = true)
    public AuthResponse refresh(RefreshRequest request) {

        Claims claims;
        try {
            claims = jwtService.parse(request.getRefreshToken());
        } catch (JwtException | IllegalArgumentException e) {
            throw new ApiException("Refresh token is invalid or expired. Please log in again.",
                    HttpStatus.UNAUTHORIZED);
        }

        if (!"refresh".equals(claims.get("type", String.class))) {
            throw new ApiException("That token is not a refresh token", HttpStatus.UNAUTHORIZED);
        }

        User user = userRepository.findByEmail(claims.getSubject())
                .orElseThrow(() -> new ApiException("User no longer exists", HttpStatus.UNAUTHORIZED));

        return issueTokens(user);
    }

    /** Counts a wrong password and locks the account once the limit is reached. */
    private void recordFailedAttempt(User user) {
        int attempts = user.getFailedAttempts() + 1;
        user.setFailedAttempts(attempts);
        if (attempts >= maxFailedAttempts) {
            user.setLockedUntil(LocalDateTime.now().plusMinutes(lockDurationMinutes));
        }
        userRepository.save(user);
    }

    private AuthResponse issueTokens(User user) {
        String access = jwtService.generateAccessToken(user.getEmail(), user.getRole().name(), user.getId());
        String refresh = jwtService.generateRefreshToken(user.getEmail());
        return new AuthResponse(access, refresh, jwtService.getAccessExpirationMs(),
                user.getFullName(), user.getEmail(), user.getRole().name());
    }
}
