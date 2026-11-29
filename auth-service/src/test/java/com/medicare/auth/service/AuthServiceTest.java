package com.medicare.auth.service;

import com.medicare.auth.dto.LoginRequest;
import com.medicare.auth.dto.RegisterRequest;
import com.medicare.auth.entity.Role;
import com.medicare.auth.entity.User;
import com.medicare.auth.exception.ApiException;
import com.medicare.auth.repository.UserRepository;
import com.medicare.auth.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/** UNIT TESTS for registration, login and the brute-force lockout. */
class AuthServiceTest {

    private UserRepository userRepository;
    private AuthService authService;
    private PasswordEncoder encoder;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        encoder = new BCryptPasswordEncoder(4); // low strength keeps tests fast
        JwtService jwtService = new JwtService(
                "MediCareHealthAllianceSuperSecretSigningKeyMustBeAtLeast256BitsLong2026",
                900000L, 604800000L);
        authService = new AuthService(userRepository, encoder, jwtService, 5, 15);

        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            if (u.getId() == null) {
                u.setId(1L);
            }
            return u;
        });
    }

    @Test
    @DisplayName("Registering stores a hashed password, never the plain text")
    void registerHashesPassword() {
        when(userRepository.existsByEmail(anyString())).thenReturn(false);

        RegisterRequest request = new RegisterRequest();
        request.setFullName("Test Patient");
        request.setEmail("patient@medicare.com");
        request.setPassword("Patient@123");
        request.setRole("PATIENT");

        authService.register(request);

        ArgumentCaptorHolder captor = new ArgumentCaptorHolder();
        verify(userRepository).save(argThat(saved -> {
            captor.user = saved;
            return true;
        }));

        assertThat(captor.user.getPassword()).isNotEqualTo("Patient@123");
        assertThat(encoder.matches("Patient@123", captor.user.getPassword())).isTrue();
    }

    @Test
    @DisplayName("Registering an email that already exists is refused with 409")
    void duplicateEmailRejected() {
        when(userRepository.existsByEmail(anyString())).thenReturn(true);

        RegisterRequest request = new RegisterRequest();
        request.setFullName("Test");
        request.setEmail("taken@medicare.com");
        request.setPassword("Patient@123");
        request.setRole("PATIENT");

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("already registered");
    }

    @Test
    @DisplayName("The 5th wrong password locks the account")
    void accountLocksAfterFiveFailures() {
        User user = existingUser("Correct@123");
        user.setFailedAttempts(4); // this attempt will be the 5th
        when(userRepository.findByEmail(anyString())).thenReturn(Optional.of(user));

        LoginRequest login = new LoginRequest();
        login.setEmail("patient@medicare.com");
        login.setPassword("WrongPassword@1");

        assertThatThrownBy(() -> authService.login(login)).isInstanceOf(ApiException.class);

        assertThat(user.getFailedAttempts()).isEqualTo(5);
        assertThat(user.getLockedUntil()).isNotNull();
        assertThat(user.getLockedUntil()).isAfter(LocalDateTime.now());
    }

    @Test
    @DisplayName("A locked account is refused even with the correct password")
    void lockedAccountRefusedEvenWhenPasswordIsRight() {
        User user = existingUser("Correct@123");
        user.setLockedUntil(LocalDateTime.now().plusMinutes(10));
        when(userRepository.findByEmail(anyString())).thenReturn(Optional.of(user));

        LoginRequest login = new LoginRequest();
        login.setEmail("patient@medicare.com");
        login.setPassword("Correct@123");

        assertThatThrownBy(() -> authService.login(login))
                .isInstanceOf(ApiException.class)
                .satisfies(e -> assertThat(((ApiException) e).getStatus()).isEqualTo(HttpStatus.LOCKED));
    }

    @Test
    @DisplayName("A successful login clears the failure counter")
    void successfulLoginResetsCounter() {
        User user = existingUser("Correct@123");
        user.setFailedAttempts(3);
        when(userRepository.findByEmail(anyString())).thenReturn(Optional.of(user));

        LoginRequest login = new LoginRequest();
        login.setEmail("patient@medicare.com");
        login.setPassword("Correct@123");

        assertThat(authService.login(login).getAccessToken()).isNotBlank();
        assertThat(user.getFailedAttempts()).isZero();
        assertThat(user.getLockedUntil()).isNull();
    }

    private User existingUser(String plainPassword) {
        User user = new User();
        user.setId(1L);
        user.setFullName("Test Patient");
        user.setEmail("patient@medicare.com");
        user.setPassword(encoder.encode(plainPassword));
        user.setRole(Role.PATIENT);
        return user;
    }

    /** Small holder so the lambda above can hand the captured user back out. */
    private static class ArgumentCaptorHolder {
        User user;
    }
}
