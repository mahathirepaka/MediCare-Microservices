package com.medicare.gateway.filter;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Runs on EVERY request before it is routed anywhere.
 *
 * This is the single security checkpoint of the platform. It checks the token once
 * here, then passes the user's identity downstream as plain headers, so Doctor,
 * Appointment and Billing services never have to parse a JWT themselves.
 */
@Component
public class JwtAuthenticationFilter implements WebFilter, Ordered {

    /** Paths anyone may call without a token - you cannot log in if login needs a login. */
    private static final List<String> OPEN_PATHS = List.of(
            "/api/auth/register",
            "/api/auth/login",
            "/api/auth/refresh",
            "/actuator"
    );

    private final SecretKey key;

    public JwtAuthenticationFilter(@Value("${jwt.secret}") String secret) {
        // The same secret is configured in auth-service. Only a token signed with
        // this exact secret will pass verification here.
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalArgumentException("JWT_SECRET must contain at least 32 UTF-8 bytes. Generate a random secret and use the identical value in Auth and Gateway.");
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 100;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {

        // A browser sends an OPTIONS "preflight" check before the real request, and that
        // check never carries a token. Blocking it would break every browser request.
        if (HttpMethod.OPTIONS.equals(exchange.getRequest().getMethod())) {
            return chain.filter(exchange);
        }

        String path = exchange.getRequest().getURI().getPath();
        if (OPEN_PATHS.stream().anyMatch(path::startsWith)) {
            return chain.filter(exchange);
        }

        ServerHttpRequest request = exchange.getRequest();
        String authHeader = request.getHeaders().getFirst("Authorization");

        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return unauthorized(exchange, "Missing or malformed Authorization header");
        }

        try {
            Claims claims = Jwts.parserBuilder()
                    .setSigningKey(key)
                    .build()
                    .parseClaimsJws(authHeader.substring(7))
                    .getBody();

            // A refresh token must not be usable as an access token.
            if (!"access".equals(claims.get("type", String.class))) {
                return unauthorized(exchange, "A refresh token cannot be used to call APIs");
            }

            // Attach the caller's identity for the downstream service.
            ServerHttpRequest mutated = request.mutate()
                    .headers(headers -> { headers.remove("X-User-Email"); headers.remove("X-User-Role"); headers.remove("X-User-Id"); })
                    .header("X-User-Email", claims.getSubject())
                    .header("X-User-Role", claims.get("role", String.class))
                    .header("X-User-Id", String.valueOf(claims.get("userId")))
                    .build();

            return chain.filter(exchange.mutate().request(mutated).build());

        } catch (JwtException | IllegalArgumentException e) {
            return unauthorized(exchange, "Invalid or expired token");
        }
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange, String message) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().add("Content-Type", "application/json");

        // This reply skips the rest of the chain, so the gateway's usual CORS headers
        // are never attached to it. Without them the browser hides the 401 from the
        // page, and the page's "token expired -> fetch a new one" logic never runs.
        String origin = exchange.getRequest().getHeaders().getOrigin();
        response.getHeaders().add("Access-Control-Allow-Origin", origin != null ? origin : "*");
        response.getHeaders().add("Vary", "Origin");

        String body = "{\"status\":401,\"message\":\"" + message + "\"}";
        DataBuffer buffer = response.bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }
}
