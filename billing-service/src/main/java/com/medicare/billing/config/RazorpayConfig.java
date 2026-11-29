
package com.medicare.billing.config;

import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RazorpayConfig {

    private static final Logger log =
            LoggerFactory.getLogger(RazorpayConfig.class);

    @Bean
    public RazorpayClient razorpayClient(
            @Value("${razorpay.key-id}") String keyId,
            @Value("${razorpay.key-secret}") String keySecret)
            throws RazorpayException {

        log.info("Razorpay Key ID loaded correctly: {}",
                keyId != null && keyId.startsWith("rzp_test_"));

        log.info("Razorpay Key Secret configured: {}",
                keySecret != null && !keySecret.isBlank());

        String effectiveKeyId =
                (keyId == null || keyId.isBlank())
                        ? "rzp_test_demo" : keyId.trim();

        String effectiveKeySecret =
                (keySecret == null || keySecret.isBlank())
                        ? "demo_secret" : keySecret.trim();

        if (keyId == null || keyId.isBlank()
                || keySecret == null || keySecret.isBlank()) {
        log.warn("Razorpay credentials missing. Payment operations are disabled for this demo.");
        }

        return new RazorpayClient(effectiveKeyId, effectiveKeySecret);
    }
}
