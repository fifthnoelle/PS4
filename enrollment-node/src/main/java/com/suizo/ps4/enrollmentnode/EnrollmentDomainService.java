package com.suizo.ps4.enrollmentnode;

import com.suizo.ps4.enrollmentnode.domain.*;
import com.suizo.ps4.enrollmentnode.repositories.AdminRepository;
import com.suizo.ps4.enrollmentnode.repositories.FacultyRepository;
import com.suizo.ps4.enrollmentnode.repositories.StudentRepository;
import com.suizo.ps4.grpc.catalog.*;
import net.devh.boot.grpc.client.inject.GrpcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalTime;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.NoSuchElementException;

@Service
public class EnrollmentDomainService {

    private final AdminRepository adminRepository;
    private final FacultyRepository facultyRepository;
    private final StudentRepository studentRepository;
    private final SeatOutboxService seatOutboxService;
    private final SeatOutboxRelay seatOutboxRelay;

    @GrpcClient("catalog-node")
    private CatalogServiceGrpc.CatalogServiceBlockingStub catalogStub;

    public EnrollmentDomainService(
            AdminRepository adminRepository,
            FacultyRepository facultyRepository,
            StudentRepository studentRepository,
            SeatOutboxService seatOutboxService,
            SeatOutboxRelay seatOutboxRelay) {
        this.adminRepository = adminRepository;
        this.facultyRepository = facultyRepository;
        this.studentRepository = studentRepository;
        this.seatOutboxService = seatOutboxService;
        this.seatOutboxRelay = seatOutboxRelay;
    }

    // ==================== Student ====================

    @Transactional
    public Student createStudent(int studentId, String firstname, String lastname, Collection<String> subjectsTaken) {
        if (studentRepository.existsById(studentId)) {
            throw new IllegalStateException("Student ID already exists: " + studentId);
        }
        Student student = new Student(studentId, firstname, lastname, Collections.emptyList(), subjectsTaken);
        return studentRepository.save(student);
    }

    @Transactional(readOnly = true)
    public Student getActiveStudent(int studentId) {
        return studentRepository.findByStudentIdAndArchivedFalse(studentId)
                .orElseThrow(() -> new NoSuchElementException("Active student not found: " + studentId));
    }

    @Transactional
    public Student editStudent(int studentId, String firstname, String lastname, Collection<String> subjectsTaken) {
        Student student = getActiveStudent(studentId);
        student.updateProfile(firstname, lastname, subjectsTaken);
        return studentRepository.save(student);
    }

    @Transactional(readOnly = true)
    public List<Student> listActiveStudents() {
        return studentRepository.findAllByArchivedFalse();
    }

    @Transactional
    public void removeStudent(int studentId) {
        Student student = getActiveStudent(studentId);
        student.archive();
        studentRepository.save(student);
    }

    // ==================== Enlist / Drop Saga ====================

    @Transactional
    public Student enlistStudent(int studentId, String sectionId) {
        Student student = getActiveStudentForUpdate(studentId);

        // 0. Ensure any pending drop/compensation for this student+section finishes before reserving
        seatOutboxRelay.drainForStudentSection(studentId, sectionId);

        // 1. Fetch section metadata & prerequisite IDs from catalog-node
        SectionResponse sectionInfo = catalogStub.getSectionDetails(
                GetSectionRequest.newBuilder().setSectionId(sectionId).build()
        );

        ScheduleProto sched = sectionInfo.getSchedule();
        if (sched == null || sched.getDays() == DaysProto.DAYS_UNSPECIFIED) {
            throw new IllegalArgumentException("Invalid schedule received from catalog-node.");
        }

        EnrolledSection enrolledSection = new EnrolledSection(
                sectionInfo.getSectionId(),
                sectionInfo.getSubjectId(),
                sched.getDays().name(),
                LocalTime.parse(sched.getStartTime()),
                LocalTime.parse(sched.getEndTime())
        );

        // 2. Validate locally first (schedule conflict, same subject, prereqs) before reserving a remote seat
        student.enlist(enrolledSection, sectionInfo.getPrerequisiteIdsList());

        // 3. Reserve seat on catalog-node (idempotent by student_id + section_id)
        SeatResponse reserveResponse;
        try {
            reserveResponse = catalogStub.reserveSeat(
                    SeatRequest.newBuilder()
                            .setSectionId(sectionId)
                            .setStudentId(studentId)
                            .build()
            );
        } catch (io.grpc.StatusRuntimeException e) {
            io.grpc.Status.Code code = e.getStatus().getCode();
            // On ambiguous network failure/timeout, catalog-node may have committed the seat — schedule safe cleanup
            if (code == io.grpc.Status.Code.DEADLINE_EXCEEDED
                    || code == io.grpc.Status.Code.UNAVAILABLE
                    || code == io.grpc.Status.Code.UNKNOWN) {
                seatOutboxService.enqueueReleaseInNewTx(studentId, sectionId);
            }
            throw e;
        }

        if (!reserveResponse.getSuccess()) {
            throw new IllegalStateException(reserveResponse.getMessage());
        }

        // 4. Persist locally; if DB write fails, compensate immediately or via durable REQUIRES_NEW outbox
        try {
            return studentRepository.saveAndFlush(student);
        } catch (RuntimeException ex) {
            try {
                catalogStub.releaseSeat(
                        SeatRequest.newBuilder()
                                .setSectionId(sectionId)
                                .setStudentId(studentId)
                                .build()
                );
            } catch (RuntimeException compEx) {
                log.warn("Immediate seat release failed for section {}; queued in outbox for retry.", sectionId, compEx);
                seatOutboxService.enqueueReleaseInNewTx(studentId, sectionId);
            }
            throw ex;
        }
    }

    @Transactional
    public Student dropSection(int studentId, String sectionId) {
        Student student = getActiveStudentForUpdate(studentId);

        boolean removed = student.cancel(sectionId);
        if (!removed) {
            throw new NoSuchElementException("Student " + studentId + " is not enrolled in section " + sectionId);
        }

        // Atomically save the drop AND record the seat-release outbox event in the same transaction.
        // Drop now succeeds even if catalog-node is down; SeatOutboxRelay syncs the seat once it returns.
        Student saved = studentRepository.saveAndFlush(student);
        seatOutboxService.enqueueReleaseInCurrentTx(studentId, sectionId);
        return saved;
    }

    @Transactional(readOnly = true)
    public List<Student> getSectionRoster(String sectionId) {
        return studentRepository.findBySections_SectionIdAndArchivedFalse(sectionId);
    }

    @Transactional
    public void recordCompletedSubject(int studentId, String subjectId) {
        // PESSIMISTIC_WRITE serializes concurrent grade syncs for the same student
        Student student = getActiveStudentForUpdate(studentId);
        if (student.recordCompletedSubject(subjectId)) {
            studentRepository.save(student);
        }
    }

    // ==================== Faculty ====================

    @Transactional
    public Faculty createFaculty(int facultyId, String firstname, String lastname) {
        if (facultyRepository.existsById(facultyId)) {
            throw new IllegalStateException("Faculty ID already exists: " + facultyId);
        }
        return facultyRepository.save(new Faculty(facultyId, firstname, lastname));
    }

    @Transactional(readOnly = true)
    public Faculty getActiveFaculty(int facultyId) {
        return facultyRepository.findByFacultyIdAndArchivedFalse(facultyId)
                .orElseThrow(() -> new NoSuchElementException("Active faculty not found: " + facultyId));
    }

    @Transactional
    public Faculty editFaculty(int facultyId, String firstname, String lastname) {
        Faculty faculty = getActiveFaculty(facultyId);
        faculty.updateProfile(firstname, lastname);
        return facultyRepository.save(faculty);
    }

    @Transactional(readOnly = true)
    public List<Faculty> listActiveFaculty() {
        return facultyRepository.findAllByArchivedFalse();
    }

    @Transactional
    public void removeFaculty(int facultyId) {
        Faculty faculty = getActiveFaculty(facultyId);

        ListSectionsResponse assigned = catalogStub.getSectionsByFaculty(
                GetSectionsByFacultyRequest.newBuilder().setFacultyId(facultyId).build()
        );
        if (assigned.getSectionsCount() > 0) {
            throw new IllegalStateException(
                    "Cannot archive faculty " + facultyId + " while assigned to active sections."
            );
        }

        faculty.archive();
        facultyRepository.save(faculty);
    }

    @Transactional(readOnly = true)
    public boolean verifyFacultyExists(int facultyId) {
        return facultyRepository.existsByFacultyIdAndArchivedFalse(facultyId);
    }

    // ==================== Admin ====================

    @Transactional
    public Admin createAdmin(int adminId, String firstname, String lastname) {
        if (adminRepository.existsById(adminId)) {
            throw new IllegalStateException("Admin ID already exists: " + adminId);
        }
        return adminRepository.save(new Admin(adminId, firstname, lastname));
    }

    @Transactional(readOnly = true)
    public Admin getActiveAdmin(int adminId) {
        return adminRepository.findByAdminIdAndArchivedFalse(adminId)
                .orElseThrow(() -> new NoSuchElementException("Active admin not found: " + adminId));
    }

    @Transactional(readOnly = true)
    public List<Admin> listActiveAdmins() {
        return adminRepository.findAllByArchivedFalse();
    }

    @Transactional
    public void removeAdmin(int adminId) {
        Admin admin = getActiveAdmin(adminId);
        if (adminRepository.countByArchivedFalse() <= 1) {
            throw new IllegalStateException("Cannot archive the last active admin.");
        }
        admin.archive();
        adminRepository.save(admin);
    }

    private static final org.slf4j.Logger log =
            org.slf4j.LoggerFactory.getLogger(EnrollmentDomainService.class);

    private Student getActiveStudentForUpdate(int studentId) {
        return studentRepository.findByStudentIdAndArchivedFalseForUpdate(studentId)
                .orElseThrow(() -> new NoSuchElementException("Active student not found: " + studentId));
    }

//    // ==================== Helpers ====================
//
//    private Schedule fromScheduleProto(ScheduleProto proto) {
//        if (proto == null || proto.getDays() == DaysProto.DAYS_UNSPECIFIED) {
//            throw new IllegalArgumentException("Invalid schedule received from catalog-node.");
//        }
//        Days days = Days.valueOf(proto.getDays().name());
//        LocalTime start = LocalTime.parse(proto.getStartTime());
//        LocalTime end = LocalTime.parse(proto.getEndTime());
//        return new Schedule(days, new Period(start, end));
//    }
}