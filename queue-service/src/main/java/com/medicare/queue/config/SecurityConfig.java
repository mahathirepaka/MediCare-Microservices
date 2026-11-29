package com.medicare.queue.config;
import com.medicare.queue.security.GatewayHeaderAuthFilter;import org.springframework.context.annotation.*;import org.springframework.http.HttpMethod;import org.springframework.security.config.annotation.web.builders.HttpSecurity;import org.springframework.security.config.http.SessionCreationPolicy;import org.springframework.security.web.*;import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
@Configuration public class SecurityConfig {private final GatewayHeaderAuthFilter filter;public SecurityConfig(GatewayHeaderAuthFilter f){filter=f;}
 @Bean public SecurityFilterChain filterChain(HttpSecurity http)throws Exception{http.csrf(c->c.disable()).sessionManagement(s->s.sessionCreationPolicy(SessionCreationPolicy.STATELESS)).authorizeHttpRequests(a->a.requestMatchers("/actuator/**").permitAll().anyRequest().authenticated()).addFilterBefore(filter,UsernamePasswordAuthenticationFilter.class);return http.build();}
}
