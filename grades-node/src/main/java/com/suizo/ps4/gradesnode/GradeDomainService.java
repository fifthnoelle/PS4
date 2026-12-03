package com.suizo.ps4.gradesnode;

import com.suizo.ps4.gradesnode.domain.Grade;
import com.suizo.ps4.gradesnode.domain.GradeOutboxEvent;
import com.suizo.ps4.gradesnode.repository.* ;
import com.suizo.ps4.grpc.catalog.CatalogServiceGrpc;
import com.suizo.ps4.grpc.catalog.GetSectionRequest;
import com.suizo.ps4.grpc.catalog.SectionResponse;
import com.suizo.ps4.grpc.enrollment.*;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import net.devh.boot.grpc.client.inject.GrpcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

@Service
public class GradeDomainService {

    private static final Set<Double> VALID_GRADES = Set.of(
            1.0, 1.25, 1.5, 1.75, 2.0, 2.25, 2.5, 2.75, 3.0, 4.0, 5.0
    );

    private final GradeRepository gradeRepository;
    private final GradeOutboxRepository gradeOutboxRepository;

    @GrpcClient("enrollment-service")
    private EnrollmentServiceGrpc.EnrollmentServiceBlockingStub enrollmentStub;

    @GrpcClient("catalog-service")
    private CatalogServiceGrpc.CatalogServiceBlockingStub catalogStub;

    public GradeDomainService(GradeRepository gradeRepository, GradeOutboxRepository gradeOutboxRepository) {
        this.gradeRepository = gradeRepository;
        this.gradeOutboxRepository = gradeOutboxRepository;
    }

    public List<Grade> getStudentGrades(int studentNumber) {
        if (studentNumber <= 0) {
            throw new IllegalArgumentException("student_number must be positive");
        }
        fetchStudentProfile(studentNumber);
        return gradeRepository.findByStudentId(studentNumber);
    }

    public List<Grade> getSectionGrades(String sectionId) {
        if (sectionId == null || sectionId.isBlank()) {
            throw new IllegalArgumentException("section_id is required");
        }
        String normalizedSectionId = sectionId.trim();
        fetchSectionDetails(normalizedSectionId);
        return gradeRepository.findBySectionId(normalizedSectionId);
    }

    @Transactional
    public Grade uploadGrade(
            int studentNumber,
            String subjectId,
            String sectionId,
            int facultyId,
            double gradeValue) {

        if (studentNumber <= 0 || facultyId <= 0) {
            throw new IllegalArgumentException("student_number and faculty_id must be positive");
        }
        if (subjectId == null || subjectId.isBlank() || sectionId == null || sectionId.isBlank()) {
            throw new IllegalArgumentException("subject_id and section_id are required");
        }
        if (!VALID_GRADES.contains(gradeValue)) {
            throw new IllegalArgumentException("Invalid grade_value: " + gradeValue + ". Allowed: " + VALID_GRADES);
        }

        String normalizedSubject = subjectId.trim().toUpperCase();
        String normalizedSection = sectionId.trim().toUpperCase();

        // 1. Verify faculty exists on enrollment-node
        verifyFacultyExists(facultyId);

        // 2. Verify section exists on catalog-node, matches subject_id, and belongs to faculty_id
        SectionResponse sectionDetails = fetchSectionDetails(normalizedSection);
        if (!sectionDetails.getSubjectId().equalsIgnoreCase(normalizedSubject)) {
            throw new IllegalArgumentException(
                    "Section " + normalizedSection + " belongs to subject " + sectionDetails.getSubjectId()
                            + ", not " + normalizedSubject
            );
        }
        if (sectionDetails.getFacultyId() != facultyId) {
            throw new StatusRuntimeException(
                    Status.PERMISSION_DENIED.withDescription(
                            "Faculty " + facultyId + " is not assigned to section " + normalizedSection
                    )
            );
        }

        // 3. Verify student exists and is enrolled in that section on enrollment-node
        StudentProfileResponse studentProfile = fetchStudentProfile(studentNumber);
        boolean isEnrolled = studentProfile.getEnrolledSectionsList().stream()
                .anyMatch(s -> s.getSectionId().equalsIgnoreCase(normalizedSection));
        if (!isEnrolled) {
            throw new StatusRuntimeException(
                    Status.FAILED_PRECONDITION.withDescription(
                            "Student " + studentNumber + " is not enrolled in section " + normalizedSection
                    )
            );
        }

        // 4. Upsert grade + atomically enqueue prerequisite sync if passing (1.0 - 3.0)
        Grade saved = gradeRepository
                .findByStudentIdAndSectionId(studentNumber, normalizedSection)
                .map(existing -> {
                    existing.updateGrade(gradeValue, facultyId);
                    return gradeRepository.save(existing);
                })
                .orElseGet(() -> gradeRepository.save(
                        new Grade(studentNumber, facultyId, normalizedSection, normalizedSubject, gradeValue)
                ));

        if (gradeValue <= 3.0) {
            gradeOutboxRepository.save(new GradeOutboxEvent(studentNumber, normalizedSubject));
        }

        return saved;
    }

    private StudentProfileResponse fetchStudentProfile(int studentNumber) {
        try {
            return enrollmentStub.getStudentProfile(
                    GetStudentRequest.newBuilder().setStudentId(studentNumber).build()
            );
        } catch (StatusRuntimeException e) {
            if (e.getStatus().getCode() == Status.Code.NOT_FOUND) {
                throw new StatusRuntimeException(
                        Status.NOT_FOUND.withDescription("Student not found: " + studentNumber)
                );
            }
            throw new StatusRuntimeException(
                    Status.UNAVAILABLE.withDescription("enrollment-node error: " + e.getStatus().getDescription())
            );
        }
    }

    private void verifyFacultyExists(int facultyId) {
        try {
            FacultyExistsResponse resp = enrollmentStub.verifyFacultyExists(
                    GetFacultyRequest.newBuilder().setFacultyId(facultyId).build()
            );
            if (!resp.getExists()) {
                throw new StatusRuntimeException(
                        Status.NOT_FOUND.withDescription("Faculty not found: " + facultyId)
                );
            }
        } catch (StatusRuntimeException e) {
            if (e.getStatus().getCode() == Status.Code.NOT_FOUND) {
                throw e;
            }
            throw new StatusRuntimeException(
                    Status.UNAVAILABLE.withDescription("enrollment-node error: " + e.getStatus().getDescription())
            );
        }
    }

    private SectionResponse fetchSectionDetails(String sectionId) {
        try {
            return catalogStub.getSectionDetails(
                    GetSectionRequest.newBuilder().setSectionId(sectionId).build()
            );
        } catch (StatusRuntimeException e) {
            if (e.getStatus().getCode() == Status.Code.NOT_FOUND) {
                throw new StatusRuntimeException(
                        Status.NOT_FOUND.withDescription("Section not found: " + sectionId)
                );
            }
            throw new StatusRuntimeException(
                    Status.UNAVAILABLE.withDescription("catalog-node error: " + e.getStatus().getDescription())
            );
        }
    }

}