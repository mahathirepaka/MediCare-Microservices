package com.medicare.appointment.controller;

import com.medicare.appointment.dto.BookingRequest;
import com.medicare.appointment.dto.WaitlistRequest;
import com.medicare.appointment.entity.Appointment;
import com.medicare.appointment.entity.WaitlistEntry;
import com.medicare.appointment.service.AppointmentService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/appointments")
public class AppointmentController {

    private final AppointmentService appointmentService;

    public AppointmentController(AppointmentService appointmentService) {
        this.appointmentService = appointmentService;
    }

    /**
     * The patient's email comes from the X-User-Email header, which the API Gateway
     * set after verifying the JWT. It is never read from the request body, so a
     * patient cannot book an appointment in somebody else's name.
     */
    @PostMapping
    public ResponseEntity<Appointment> book(@RequestHeader("X-User-Email") String patientEmail,
                                             @Valid @RequestBody BookingRequest request) {
        return ResponseEntity.ok(appointmentService.book(patientEmail, request));
    }

    @GetMapping("/my")
    public List<Appointment> myAppointments(@RequestHeader("X-User-Email") String patientEmail) {
        return appointmentService.findMine(patientEmail);
    }

    @GetMapping("/{id}")
    public Appointment getOne(@PathVariable Long id) {
        return appointmentService.findById(id);
    }

    @GetMapping("/doctor/{doctorId}")
    public List<Appointment> byDoctor(@PathVariable Long doctorId) {
        return appointmentService.findByDoctor(doctorId);
    }

    @PutMapping("/{id}/cancel")
    public Appointment cancel(@PathVariable Long id,
                              @RequestHeader("X-User-Email") String patientEmail,
                              @RequestHeader(value = "X-User-Role", required = false) String role) {
        return appointmentService.cancel(id, patientEmail, role);
    }

    @PostMapping("/waitlist")
    public ResponseEntity<WaitlistEntry> joinWaitlist(@RequestHeader("X-User-Email") String patientEmail,
                                                       @Valid @RequestBody WaitlistRequest request) {
        return ResponseEntity.ok(appointmentService.joinWaitlist(patientEmail, request));
    }

    @GetMapping("/waitlist/slot/{slotId}")
    public List<WaitlistEntry> waitlistForSlot(@PathVariable Long slotId) {
        return appointmentService.findWaitlist(slotId);
    }
}
