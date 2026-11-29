package com.medicare.appointment;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * Appointment Service - owns the booking lifecycle.
 *
 * It is the orchestrator of the main flow required by the brief:
 *     Appointment  ->  Doctor (reserve the slot)  ->  Billing (create the invoice)
 */
@SpringBootApplication
@EnableFeignClients
public class AppointmentServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(AppointmentServiceApplication.class, args);
    }
}
