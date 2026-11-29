package com.medicare.doctor.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.medicare.doctor.dto.DoctorRequest;
import com.medicare.doctor.entity.Doctor;
import com.medicare.doctor.entity.Slot;
import com.medicare.doctor.entity.SlotStatus;
import com.medicare.doctor.repository.DoctorRepository;
import com.medicare.doctor.repository.SlotRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * INTEGRATION TESTS.
 *
 * Unlike the unit tests, these start the real Spring application with a real
 * (in-memory) database and send real HTTP requests through the security filters
 * and controllers.
 *
 * The X-User-Email / X-User-Role headers stand in for the API Gateway, which is
 * what sets them in production after checking the JWT.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DoctorApiIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private DoctorRepository doctorRepository;
    @Autowired private SlotRepository slotRepository;
    @Autowired private ObjectMapper objectMapper;

    @BeforeEach
    void cleanDatabase() {
        slotRepository.deleteAll();
        doctorRepository.deleteAll();
    }

    @Test
    @DisplayName("A request with no identity headers is rejected")
    void requestWithoutIdentityIsRejected() throws Exception {
        mockMvc.perform(get("/api/doctors"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @DisplayName("An ADMIN can create a doctor")
    void adminCanCreateDoctor() throws Exception {
        mockMvc.perform(post("/api/doctors")
                        .header("X-User-Email", "admin@medicare.com")
                        .header("X-User-Role", "ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(doctorRequest())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Ramesh Rao"))
                .andExpect(jsonPath("$.consultationFee").value(800.0));
    }

    @Test
    @DisplayName("A PATIENT cannot create a doctor - role rules are enforced")
    void patientCannotCreateDoctor() throws Exception {
        mockMvc.perform(post("/api/doctors")
                        .header("X-User-Email", "patient@medicare.com")
                        .header("X-User-Role", "PATIENT")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(doctorRequest())))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("A PATIENT can read the doctor list")
    void patientCanReadDoctors() throws Exception {
        doctorRepository.save(sampleDoctor());

        mockMvc.perform(get("/api/doctors")
                        .header("X-User-Email", "patient@medicare.com")
                        .header("X-User-Role", "PATIENT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].fullName").value("Ramesh Rao"));
    }

    @Test
    @DisplayName("A PATIENT can reserve a slot - the booking path is not blocked by role rules")
    void patientCanReserveSlot() throws Exception {
        Doctor doctor = doctorRepository.save(sampleDoctor());
        Slot slot = slotRepository.save(sampleSlot(doctor.getId()));

        mockMvc.perform(put("/api/doctors/slots/" + slot.getId() + "/reserve")
                        .header("X-User-Email", "patient@medicare.com")
                        .header("X-User-Role", "PATIENT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("BOOKED"));
    }

    @Test
    @DisplayName("Reserving the same slot twice returns 409 Conflict")
    void doubleBookingIsRejected() throws Exception {
        Doctor doctor = doctorRepository.save(sampleDoctor());
        Slot slot = slotRepository.save(sampleSlot(doctor.getId()));

        mockMvc.perform(put("/api/doctors/slots/" + slot.getId() + "/reserve")
                        .header("X-User-Email", "first@medicare.com")
                        .header("X-User-Role", "PATIENT"))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/doctors/slots/" + slot.getId() + "/reserve")
                        .header("X-User-Email", "second@medicare.com")
                        .header("X-User-Role", "PATIENT"))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("Only AVAILABLE slots are listed for booking")
    void onlyAvailableSlotsAreListed() throws Exception {
        Doctor doctor = doctorRepository.save(sampleDoctor());
        slotRepository.save(sampleSlot(doctor.getId()));

        Slot taken = sampleSlot(doctor.getId());
        taken.setStartTime(LocalTime.of(11, 0));
        taken.setEndTime(LocalTime.of(11, 30));
        taken.setStatus(SlotStatus.BOOKED);
        slotRepository.save(taken);

        mockMvc.perform(get("/api/doctors/" + doctor.getId() + "/slots")
                        .header("X-User-Email", "patient@medicare.com")
                        .header("X-User-Role", "PATIENT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].status").value("AVAILABLE"));
    }

    @Test
    @DisplayName("Invalid input is rejected with a clear message")
    void invalidDoctorRejected() throws Exception {
        DoctorRequest bad = doctorRequest();
        bad.setConsultationFee(-100.0);

        mockMvc.perform(post("/api/doctors")
                        .header("X-User-Email", "admin@medicare.com")
                        .header("X-User-Role", "ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(bad)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").exists());
    }

    private DoctorRequest doctorRequest() {
        DoctorRequest request = new DoctorRequest();
        request.setFullName("Ramesh Rao");
        request.setSpecialization("Cardiology");
        request.setEmail("ramesh@medicare.com");
        request.setPhone("9876543210");
        request.setFacility("Vijayawada Main");
        request.setConsultationFee(800.0);
        request.setExperienceYears(12);
        return request;
    }

    private Doctor sampleDoctor() {
        Doctor doctor = new Doctor();
        doctor.setFullName("Ramesh Rao");
        doctor.setSpecialization("Cardiology");
        doctor.setEmail("ramesh@medicare.com");
        doctor.setPhone("9876543210");
        doctor.setFacility("Vijayawada Main");
        doctor.setConsultationFee(800.0);
        doctor.setExperienceYears(12);
        return doctor;
    }

    private Slot sampleSlot(Long doctorId) {
        Slot slot = new Slot();
        slot.setDoctorId(doctorId);
        slot.setDate(LocalDate.now().plusDays(1));
        slot.setStartTime(LocalTime.of(10, 0));
        slot.setEndTime(LocalTime.of(10, 30));
        slot.setStatus(SlotStatus.AVAILABLE);
        return slot;
    }
}
