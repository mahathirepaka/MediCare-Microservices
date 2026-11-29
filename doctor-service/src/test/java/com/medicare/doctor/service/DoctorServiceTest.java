package com.medicare.doctor.service;

import com.medicare.doctor.dto.SlotRequest;
import com.medicare.doctor.entity.Doctor;
import com.medicare.doctor.entity.Slot;
import com.medicare.doctor.entity.SlotStatus;
import com.medicare.doctor.exception.ApiException;
import com.medicare.doctor.repository.DoctorRepository;
import com.medicare.doctor.repository.SlotRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

/** UNIT TESTS for slot reservation rules. */
class DoctorServiceTest {

    private DoctorRepository doctorRepository;
    private SlotRepository slotRepository;
    private DoctorService doctorService;

    @BeforeEach
    void setUp() {
        doctorRepository = mock(DoctorRepository.class);
        slotRepository = mock(SlotRepository.class);
        doctorService = new DoctorService(doctorRepository, slotRepository);
        when(slotRepository.save(any(Slot.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    @DisplayName("Reserving a free slot marks it BOOKED")
    void reserveFreeSlot() {
        when(slotRepository.findById(1L)).thenReturn(Optional.of(slot(SlotStatus.AVAILABLE)));

        assertThat(doctorService.reserveSlot(1L).getStatus()).isEqualTo(SlotStatus.BOOKED);
    }

    @Test
    @DisplayName("Reserving an already booked slot is refused with 409 Conflict")
    void reserveBookedSlotRejected() {
        when(slotRepository.findById(1L)).thenReturn(Optional.of(slot(SlotStatus.BOOKED)));

        assertThatThrownBy(() -> doctorService.reserveSlot(1L))
                .isInstanceOf(ApiException.class)
                .satisfies(e -> assertThat(((ApiException) e).getStatus()).isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    @DisplayName("Releasing a slot makes it AVAILABLE again")
    void releaseSlot() {
        when(slotRepository.findById(1L)).thenReturn(Optional.of(slot(SlotStatus.BOOKED)));

        assertThat(doctorService.releaseSlot(1L).getStatus()).isEqualTo(SlotStatus.AVAILABLE);
    }

    @Test
    @DisplayName("An unknown slot id gives 404, not a null pointer")
    void unknownSlotGives404() {
        when(slotRepository.findById(anyLong())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> doctorService.reserveSlot(999L))
                .isInstanceOf(ApiException.class)
                .satisfies(e -> assertThat(((ApiException) e).getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    @DisplayName("A slot whose end time is before its start time is refused")
    void backwardsSlotRejected() {
        when(doctorRepository.findById(1L)).thenReturn(Optional.of(new Doctor()));

        SlotRequest request = new SlotRequest();
        request.setDate(LocalDate.now().plusDays(1));
        request.setStartTime(LocalTime.of(11, 0));
        request.setEndTime(LocalTime.of(10, 0));

        assertThatThrownBy(() -> doctorService.addSlot(1L, request))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("End time must be after start time");
    }

    @Test
    @DisplayName("The same time block cannot be added to a doctor twice")
    void duplicateSlotRejected() {
        when(doctorRepository.findById(1L)).thenReturn(Optional.of(new Doctor()));
        when(slotRepository.existsByDoctorIdAndDateAndStartTime(anyLong(), any(), any())).thenReturn(true);

        SlotRequest request = new SlotRequest();
        request.setDate(LocalDate.now().plusDays(1));
        request.setStartTime(LocalTime.of(10, 0));
        request.setEndTime(LocalTime.of(10, 30));

        assertThatThrownBy(() -> doctorService.addSlot(1L, request))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("already has a slot");
    }

    private Slot slot(SlotStatus status) {
        Slot slot = new Slot();
        slot.setId(1L);
        slot.setDoctorId(1L);
        slot.setDate(LocalDate.now().plusDays(1));
        slot.setStartTime(LocalTime.of(10, 0));
        slot.setEndTime(LocalTime.of(10, 30));
        slot.setStatus(status);
        return slot;
    }
}
