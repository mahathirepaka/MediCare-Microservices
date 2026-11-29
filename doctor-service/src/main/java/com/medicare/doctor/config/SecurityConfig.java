package com.medicare.doctor.config;

import com.medicare.doctor.security.GatewayHeaderAuthFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final GatewayHeaderAuthFilter gatewayHeaderAuthFilter;

    public SecurityConfig(GatewayHeaderAuthFilter gatewayHeaderAuthFilter) {
        this.gatewayHeaderAuthFilter = gatewayHeaderAuthFilter;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/actuator/**").permitAll()

                // ORDER MATTERS: Spring Security uses the FIRST rule that matches.
                // These internal endpoints are called by Appointment Service while a
                // PATIENT is booking or cancelling, so they must be listed BEFORE the
                // general /api/doctors/** admin rules below - otherwise a patient
                // booking would be rejected with 403.
                .requestMatchers(HttpMethod.PUT, "/api/doctors/slots/*/reserve").authenticated()
                .requestMatchers(HttpMethod.PUT, "/api/doctors/slots/*/release").authenticated()

                // Managing doctor profiles and their schedules is an admin job.
                .requestMatchers(HttpMethod.POST, "/api/doctors").hasAuthority("ROLE_ADMIN")
                .requestMatchers(HttpMethod.POST, "/api/doctors/*/slots").hasAnyAuthority("ROLE_ADMIN", "ROLE_DOCTOR")
                .requestMatchers(HttpMethod.PUT, "/api/doctors/*").hasAnyAuthority("ROLE_ADMIN", "ROLE_DOCTOR")
                .requestMatchers(HttpMethod.DELETE, "/api/doctors/**").hasAuthority("ROLE_ADMIN")

                // Reading doctors and free slots is open to any logged-in user.
                .anyRequest().authenticated()
            )
            .addFilterBefore(gatewayHeaderAuthFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
