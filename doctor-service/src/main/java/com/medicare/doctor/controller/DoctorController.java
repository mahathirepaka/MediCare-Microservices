package com.medicare.doctor.controller;

import com.medicare.doctor.dto.DoctorRequest;
import com.medicare.doctor.dto.SlotRequest;
import com.medicare.doctor.entity.Doctor;
import com.medicare.doctor.entity.Slot;
import com.medicare.doctor.service.DoctorService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/doctors")
public class DoctorController {

    private final DoctorService doctorService;

    public DoctorController(DoctorService doctorService) {
        this.doctorService = doctorService;
    }

    @GetMapping
    public List<Doctor> getAll(@RequestParam(required = false) String specialization) {
        return (specialization == null || specialization.isBlank())
                ? doctorService.findAll()
                : doctorService.findBySpecialization(specialization);
    }

    @GetMapping("/{id}")
    public Doctor getOne(@PathVariable Long id) {
        return doctorService.findById(id);
    }

    @PostMapping
    public ResponseEntity<Doctor> create(@Valid @RequestBody DoctorRequest request) {
        return ResponseEntity.ok(doctorService.create(request));
    }

    @PutMapping("/{id}")
    public Doctor update(@PathVariable Long id, @Valid @RequestBody DoctorRequest request) {
        return doctorService.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        doctorService.delete(id);
        return ResponseEntity.noContent().build();
    }

    // ---------------- Slots ----------------

    @PostMapping("/{id}/slots")
    public ResponseEntity<Slot> addSlot(@PathVariable Long id, @Valid @RequestBody SlotRequest request) {
        return ResponseEntity.ok(doctorService.addSlot(id, request));
    }

    /** Free slots by default; pass ?date=yyyy-MM-dd or ?all=true for other views. */
    @GetMapping("/{id}/slots")
    public List<Slot> getSlots(
            @PathVariable Long id,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false, defaultValue = "false") boolean all) {

        if (date != null) {
            return doctorService.findSlotsByDate(id, date);
        }
        return all ? doctorService.findAllSlots(id) : doctorService.findAvailableSlots(id);
    }

    @GetMapping("/slots/{slotId}")
    public Slot getSlot(@PathVariable Long slotId) {
        return doctorService.findSlot(slotId);
    }

    /** Internal: called by Appointment Service via Feign while booking. */
    @PutMapping("/slots/{slotId}/reserve")
    public Slot reserveSlot(@PathVariable Long slotId) {
        return doctorService.reserveSlot(slotId);
    }

    /** Internal: called by Appointment Service via Feign while cancelling. */
    @PutMapping("/slots/{slotId}/release")
    public Slot releaseSlot(@PathVariable Long slotId) {
        return doctorService.releaseSlot(slotId);
    }
}
