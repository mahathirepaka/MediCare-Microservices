package com.medicare.doctor.config;

import com.medicare.doctor.entity.Doctor;
import com.medicare.doctor.entity.Slot;
import com.medicare.doctor.entity.SlotStatus;
import com.medicare.doctor.repository.DoctorRepository;
import com.medicare.doctor.repository.SlotRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Fills an empty database with demo doctors and slots on startup, so a demo never
 * needs data typed in by hand.
 *
 * It only runs when the doctors table is empty, so restarts do not create duplicates.
 */
@Component
@Profile("!test")
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final DoctorRepository doctorRepository;
    private final SlotRepository slotRepository;

    public DataSeeder(DoctorRepository doctorRepository, SlotRepository slotRepository) {
        this.doctorRepository = doctorRepository;
        this.slotRepository = slotRepository;
    }

    @Override
    public void run(String... args) {

        if (doctorRepository.count() > 0) {
            log.info("Seed skipped: {} doctors already present.", doctorRepository.count());
            return;
        }

        log.info("Empty database detected - seeding demo doctors and slots...");

        List<Doctor> doctors = new ArrayList<>(List.of(
                doctor("Ramesh Rao",    "Cardiology",       "ramesh@medicare.com",  "9876543210", "Vijayawada Main",  800.0,  12),
                doctor("Priya Sharma",  "Pediatrics",       "priya@medicare.com",   "9876543211", "Vijayawada Main",  600.0,   8),
                doctor("Anil Kumar",    "Orthopedics",      "anil@medicare.com",    "9876543212", "Guntur Branch",    900.0,  15),
                doctor("Lakshmi Reddy", "Dermatology",      "lakshmi@medicare.com", "9876543213", "Guntur Branch",    700.0,   6),
                doctor("Suresh Babu",   "General Medicine", "suresh@medicare.com",  "9876543214", "Tenali Clinic",    400.0,  20),
                doctor("Kavitha Rao",   "Neurology",        "kavitha@medicare.com", "9876543215", "Vijayawada Main", 1200.0,  10)
        ));

        doctors = doctorRepository.saveAll(doctors);

        LocalTime[][] times = {
                {LocalTime.of(9, 0),  LocalTime.of(9, 30)},
                {LocalTime.of(10, 0), LocalTime.of(10, 30)},
                {LocalTime.of(11, 0), LocalTime.of(11, 30)},
                {LocalTime.of(14, 0), LocalTime.of(14, 30)},
                {LocalTime.of(15, 0), LocalTime.of(15, 30)}
        };

        List<Slot> slots = new ArrayList<>();
        for (Doctor d : doctors) {
            for (int dayOffset = 1; dayOffset <= 3; dayOffset++) {
                LocalDate date = LocalDate.now().plusDays(dayOffset);
                for (LocalTime[] t : times) {
                    Slot slot = new Slot();
                    slot.setDoctorId(d.getId());
                    slot.setDate(date);
                    slot.setStartTime(t[0]);
                    slot.setEndTime(t[1]);
                    slot.setStatus(SlotStatus.AVAILABLE);
                    slots.add(slot);
                }
            }
        }
        slotRepository.saveAll(slots);

        log.info("Seed complete: {} doctors, {} slots.", doctors.size(), slots.size());
    }

    private Doctor doctor(String name, String spec, String email, String phone,
                          String facility, Double fee, int years) {
        Doctor d = new Doctor();
        d.setFullName(name);
        d.setSpecialization(spec);
        d.setEmail(email);
        d.setPhone(phone);
        d.setFacility(facility);
        d.setConsultationFee(fee);
        d.setExperienceYears(years);
        return d;
    }
}
