package com.medicare.doctor;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Doctor Service - owns physician profiles and their availability slots.
 *
 * It is the only service allowed to change a slot's status, which is what makes
 * "no two patients get the same slot" enforceable in one place.
 */
@SpringBootApplication
public class DoctorServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(DoctorServiceApplication.class, args);
    }
}
