package com.medicare.appointment.config;

import feign.RequestInterceptor;
import feign.RequestTemplate;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Carries the caller's identity onto every outgoing Feign call.
 *
 * The gateway verified the JWT once and set these headers. Without this
 * interceptor the next service in the chain would see an anonymous request and
 * reject it - so the chain Appointment -> Doctor -> Billing would break halfway.
 */
@Configuration
public class FeignHeaderPropagation {

    private static final String[] FORWARDED = {"X-User-Email", "X-User-Role", "X-User-Id"};

    @Bean
    public RequestInterceptor forwardIdentityHeaders() {
        return (RequestTemplate template) -> {
            ServletRequestAttributes attributes =
                    (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attributes == null) {
                return;
            }
            HttpServletRequest request = attributes.getRequest();
            for (String header : FORWARDED) {
                String value = request.getHeader(header);
                if (value != null) {
                    template.header(header, value);
                }
            }
        };
    }
}
