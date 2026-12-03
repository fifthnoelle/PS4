package com.suizo.ps4.catalognode;

import com.suizo.ps4.catalognode.domain.*;
import com.suizo.ps4.catalognode.repositories.RoomRepository;
import com.suizo.ps4.catalognode.repositories.*;
import com.suizo.ps4.catalognode.repositories.SectionRepository;
import com.suizo.ps4.catalognode.repositories.SubjectRepository;
import com.suizo.ps4.grpc.enrollment.EnrollmentServiceGrpc;
import com.suizo.ps4.grpc.enrollment.FacultyExistsResponse;
import com.suizo.ps4.grpc.enrollment.GetFacultyRequest;
import net.devh.boot.grpc.client.inject.GrpcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class CatalogDomainService {

    private final RoomRepository roomRepository;
    private final SubjectRepository subjectRepository;
    private final SectionRepository sectionRepository;
    private final SeatReservationRepository seatReservationRepository;

    @GrpcClient("enrollment-node")
    private EnrollmentServiceGrpc.EnrollmentServiceBlockingStub enrollmentStub;

    public CatalogDomainService(
            RoomRepository roomRepository,
            SubjectRepository subjectRepository,
            SectionRepository sectionRepository,
            SeatReservationRepository seatReservationRepository) {
        this.roomRepository = roomRepository;
        this.subjectRepository = subjectRepository;
        this.sectionRepository = sectionRepository;
        this.seatReservationRepository = seatReservationRepository;
    }

    // ==================== Room ====================

    @Transactional
    public Room createRoom(String roomId, int capacity) {
        if (roomRepository.existsByRoomId(roomId)) {
            throw new IllegalStateException("Room ID already exists: " + roomId);
        }
        return roomRepository.save(new Room(roomId, capacity));
    }

    @Transactional(readOnly = true)
    public Room getActiveRoom(String roomId) {
        return roomRepository.findByRoomIdAndArchivedFalse(roomId)
                .orElseThrow(() -> new NoSuchElementException("Active room not found: " + roomId));
    }

    @Transactional(readOnly = true)
    public List<Room> listActiveRooms() {
        return roomRepository.findAllByArchivedFalse();
    }

    @Transactional
    public void removeRoom(String roomId) {
        Room room = getActiveRoom(roomId);

        if (sectionRepository.existsByRoom_RoomIdAndArchivedFalse(roomId)) {
            throw new IllegalStateException("Cannot archive room " + roomId + " with active sections.");
        }

        room.archive();
        roomRepository.save(room);
    }

    // ==================== Subject ====================

    @Transactional
    public Subject createSubject(String subjectId, Collection<String> prerequisiteIds) {
        if (subjectRepository.existsBySubjectId(subjectId)) {
            throw new IllegalStateException("Subject ID already exists: " + subjectId);
        }

        Set<Subject> prerequisites = new HashSet<>();
        if (prerequisiteIds != null) {
            for (String prereqId : prerequisiteIds) {
                Subject prereq = subjectRepository.findBySubjectIdAndArchivedFalse(prereqId)
                        .orElseThrow(() -> new NoSuchElementException("Active prerequisite subject not found: " + prereqId));
                prerequisites.add(prereq);
            }
        }

        return subjectRepository.save(new Subject(subjectId, prerequisites));
    }

    @Transactional(readOnly = true)
    public Subject getActiveSubject(String subjectId) {
        return subjectRepository.findBySubjectIdAndArchivedFalse(subjectId)
                .orElseThrow(() -> new NoSuchElementException("Active subject not found: " + subjectId));
    }

    @Transactional(readOnly = true)
    public List<Subject> listActiveSubjects() {
        return subjectRepository.findAllByArchivedFalse();
    }

    @Transactional
    public void removeSubject(String subjectId) {
        Subject subject = getActiveSubject(subjectId);

        if (sectionRepository.existsBySubject_SubjectIdAndArchivedFalse(subjectId)) {
            throw new IllegalStateException("Cannot archive subject " + subjectId + " offered by active sections.");
        }

        if (subjectRepository.existsByPrerequisites_SubjectIdAndArchivedFalse(subjectId)) {
            throw new IllegalStateException("Cannot archive subject " + subjectId + " required as a prerequisite by active subjects.");
        }

        subject.archive();
        subjectRepository.save(subject);
    }

    // ==================== Section ====================

    @Transactional
    public Section createSection(String sectionId, String subjectId, Schedule schedule, String roomId, int facultyId) {
        if (sectionRepository.existsBySectionId(sectionId)) {
            throw new IllegalStateException("Section ID already exists: " + sectionId);
        }

        verifyFacultyExists(facultyId);
        Subject subject = getActiveSubject(subjectId);
        Room room = getActiveRoom(roomId);
        checkFacultyScheduleConflict(facultyId, schedule, null);

        Section section = new Section(sectionId, subject, schedule, room, facultyId);
        return sectionRepository.save(section);
    }

    @Transactional
    public Section editSection(String sectionId, String subjectId, Schedule schedule, String roomId, int facultyId) {
        Section section = getActiveSection(sectionId);

        verifyFacultyExists(facultyId);
        Subject subject = getActiveSubject(subjectId);
        Room room = getActiveRoom(roomId);
        checkFacultyScheduleConflict(facultyId, schedule, sectionId);

        section.updateDetails(subject, schedule, room, facultyId);
        return sectionRepository.save(section);
    }

    @Transactional(readOnly = true)
    public Section getActiveSection(String sectionId) {
        return sectionRepository.findBySectionIdAndArchivedFalse(sectionId)
                .orElseThrow(() -> new NoSuchElementException("Active section not found: " + sectionId));
    }

    @Transactional(readOnly = true)
    public List<Section> listActiveSections() {
        return sectionRepository.findAllByArchivedFalse();
    }

    @Transactional(readOnly = true)
    public List<Section> getSectionsByFaculty(int facultyId) {
        return sectionRepository.findByFacultyIdAndArchivedFalse(facultyId);
    }

    @Transactional
    public void removeSection(String sectionId) {
        Section section = getActiveSection(sectionId);
        section.archive();
        sectionRepository.save(section);
    }

    // ==================== Seats ====================

    @Transactional
    public Section reserveSeat(String sectionId, int studentId) {
        // Idempotent: if this student already holds a seat here, return without incrementing again
        if (seatReservationRepository.existsBySectionIdAndStudentId(sectionId, studentId)) {
            return getActiveSection(sectionId);
        }

        int updated = sectionRepository.tryIncrementSeats(sectionId);
        if (updated == 0) {
            Section section = getActiveSection(sectionId);
            throw new CapacityException(
                    "Section " + sectionId + " is at full capacity (" + section.getRoom().getCapacity() + ")."
            );
        }

        seatReservationRepository.save(new SeatReservation(sectionId, studentId));
        return getActiveSection(sectionId);
    }

    @Transactional
    public Section releaseSeat(String sectionId, int studentId) {
        // Idempotent: only decrement if an active reservation record was actually deleted
        int deleted = seatReservationRepository.deleteBySectionIdAndStudentId(sectionId, studentId);
        if (deleted > 0) {
            sectionRepository.decrementSeats(sectionId);
        }
        return sectionRepository.findBySectionId(sectionId)
                .orElseThrow(() -> new NoSuchElementException("Section not found: " + sectionId));
    }

    // ==================== Helpers ====================

    private void verifyFacultyExists(int facultyId) {
        FacultyExistsResponse response = enrollmentStub.verifyFacultyExists(
                GetFacultyRequest.newBuilder().setFacultyId(facultyId).build()
        );
        if (!response.getExists()) {
            throw new NoSuchElementException("Active faculty not found: " + facultyId);
        }
    }

    private void checkFacultyScheduleConflict(int facultyId, Schedule candidateSchedule, String excludeSectionId) {
        for (Section existing : sectionRepository.findByFacultyIdAndArchivedFalse(facultyId)) {
            if (excludeSectionId != null && excludeSectionId.equals(existing.getSectionId())) {
                continue;
            }
            existing.getSchedule().checkOverlap(candidateSchedule);
        }
    }
}