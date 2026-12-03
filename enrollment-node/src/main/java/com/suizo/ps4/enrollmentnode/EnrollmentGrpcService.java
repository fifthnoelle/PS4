package com.suizo.ps4.enrollmentnode;

import com.suizo.ps4.enrollmentnode.domain.Admin;
import com.suizo.ps4.enrollmentnode.domain.EnrolledSection;
import com.suizo.ps4.enrollmentnode.domain.Faculty;
import com.suizo.ps4.enrollmentnode.domain.PrereqMissingException;
import com.suizo.ps4.enrollmentnode.domain.Student;
import com.suizo.ps4.grpc.enrollment.*;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.stub.StreamObserver;
import net.devh.boot.grpc.server.service.GrpcService;

import java.util.Collection;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.function.Supplier;

@GrpcService
public class EnrollmentGrpcService extends EnrollmentServiceGrpc.EnrollmentServiceImplBase {

    private final EnrollmentDomainService enrollmentDomainService;

    public EnrollmentGrpcService(EnrollmentDomainService enrollmentDomainService) {
        this.enrollmentDomainService = enrollmentDomainService;
    }

    // ==================== Student RPCs ====================

    @Override
    public void getStudentProfile(GetStudentRequest request, StreamObserver<StudentProfileResponse> responseObserver) {
        execute(() -> toStudentProfileResponse(
                enrollmentDomainService.getActiveStudent(request.getStudentId())
        ), responseObserver);
    }

    @Override
    public void enlistSection(EnlistmentRequest request, StreamObserver<StudentProfileResponse> responseObserver) {
        execute(() -> toStudentProfileResponse(
                enrollmentDomainService.enlistStudent(request.getStudentId(), request.getSectionId())
        ), responseObserver);
    }

    @Override
    public void dropSection(EnlistmentRequest request, StreamObserver<StudentProfileResponse> responseObserver) {
        execute(() -> toStudentProfileResponse(
                enrollmentDomainService.dropSection(request.getStudentId(), request.getSectionId())
        ), responseObserver);
    }

    @Override
    public void createStudent(CreateStudentRequest request, StreamObserver<StudentProfileResponse> responseObserver) {
        executeCreate(() -> toStudentProfileResponse(
                enrollmentDomainService.createStudent(
                        request.getStudentId(),
                        request.getFirstname(),
                        request.getLastname(),
                        request.getSubjectsTakenList()
                )
        ), responseObserver);
    }

    @Override
    public void editStudentProfile(EditStudentProfileRequest request, StreamObserver<StudentProfileResponse> responseObserver) {
        Collection<String> subjectsTaken = request.getUpdateSubjectsTaken()
                ? request.getSubjectsTakenList()
                : null;

        execute(() -> toStudentProfileResponse(
                enrollmentDomainService.editStudent(
                        request.getStudentId(),
                        request.getFirstname(),
                        request.getLastname(),
                        subjectsTaken
                )
        ), responseObserver);
    }

    @Override
    public void removeStudent(GetStudentRequest request, StreamObserver<OperationStatusResponse> responseObserver) {
        executeRemove(
                () -> enrollmentDomainService.removeStudent(request.getStudentId()),
                "Student " + request.getStudentId() + " archived.",
                responseObserver
        );
    }

    @Override
    public void recordCompletedSubject(
            RecordCompletedSubjectRequest request,
            StreamObserver<OperationStatusResponse> responseObserver) {
        try {
            enrollmentDomainService.recordCompletedSubject(
                    request.getStudentId(),
                    request.getSubjectId()
            );
            responseObserver.onNext(OperationStatusResponse.newBuilder()
                    .setSuccess(true)
                    .setMessage("Recorded completed subject " + request.getSubjectId())
                    .build());
            responseObserver.onCompleted();
        } catch (NoSuchElementException e) {
            responseObserver.onError(Status.NOT_FOUND.withDescription(e.getMessage()).asRuntimeException());
        } catch (IllegalArgumentException | IllegalStateException e) {
            responseObserver.onError(Status.FAILED_PRECONDITION.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    // ==================== Faculty + Admin Shared RPCs ====================

    @Override
    public void listStudents(ListStudentsRequest request, StreamObserver<ListStudentsResponse> responseObserver) {
        execute(() -> {
            List<StudentProfileResponse> students = enrollmentDomainService.listActiveStudents().stream()
                    .map(this::toStudentProfileResponse)
                    .toList();
            return ListStudentsResponse.newBuilder().addAllStudents(students).build();
        }, responseObserver);
    }

    @Override
    public void listFaculty(ListFacultyRequest request, StreamObserver<ListFacultyResponse> responseObserver) {
        execute(() -> {
            List<FacultyProfileResponse> facultyList = enrollmentDomainService.listActiveFaculty().stream()
                    .map(this::toFacultyProfileResponse)
                    .toList();
            return ListFacultyResponse.newBuilder().addAllFaculty(facultyList).build();
        }, responseObserver);
    }

    @Override
    public void getSectionStudents(GetSectionStudentsRequest request, StreamObserver<ListStudentsResponse> responseObserver) {
        execute(() -> {
            List<StudentProfileResponse> roster = enrollmentDomainService.getSectionRoster(request.getSectionId()).stream()
                    .map(this::toStudentProfileResponse)
                    .toList();
            return ListStudentsResponse.newBuilder().addAllStudents(roster).build();
        }, responseObserver);
    }

    @Override
    public void getFacultyProfile(GetFacultyRequest request, StreamObserver<FacultyProfileResponse> responseObserver) {
        execute(() -> toFacultyProfileResponse(
                enrollmentDomainService.getActiveFaculty(request.getFacultyId())
        ), responseObserver);
    }

    @Override
    public void verifyFacultyExists(GetFacultyRequest request, StreamObserver<FacultyExistsResponse> responseObserver) {
        execute(() -> FacultyExistsResponse.newBuilder()
                .setExists(enrollmentDomainService.verifyFacultyExists(request.getFacultyId()))
                .build(), responseObserver);
    }

    // ==================== Admin-Only RPCs ====================

    @Override
    public void getAdminProfile(GetAdminRequest request, StreamObserver<AdminProfileResponse> responseObserver) {
        execute(() -> toAdminProfileResponse(
                enrollmentDomainService.getActiveAdmin(request.getAdminId())
        ), responseObserver);
    }

    @Override
    public void createFaculty(CreateFacultyRequest request, StreamObserver<FacultyProfileResponse> responseObserver) {
        executeCreate(() -> toFacultyProfileResponse(
                enrollmentDomainService.createFaculty(
                        request.getFacultyId(),
                        request.getFirstname(),
                        request.getLastname()
                )
        ), responseObserver);
    }

    @Override
    public void createAdmin(CreateAdminRequest request, StreamObserver<AdminProfileResponse> responseObserver) {
        executeCreate(() -> toAdminProfileResponse(
                enrollmentDomainService.createAdmin(
                        request.getAdminId(),
                        request.getFirstname(),
                        request.getLastname()
                )
        ), responseObserver);
    }

    @Override
    public void editFacultyProfile(EditFacultyProfileRequest request, StreamObserver<FacultyProfileResponse> responseObserver) {
        execute(() -> toFacultyProfileResponse(
                enrollmentDomainService.editFaculty(
                        request.getFacultyId(),
                        request.getFirstname(),
                        request.getLastname()
                )
        ), responseObserver);
    }

    @Override
    public void removeFaculty(GetFacultyRequest request, StreamObserver<OperationStatusResponse> responseObserver) {
        executeRemove(
                () -> enrollmentDomainService.removeFaculty(request.getFacultyId()),
                "Faculty " + request.getFacultyId() + " archived.",
                responseObserver
        );
    }

    @Override
    public void removeAdmin(GetAdminRequest request, StreamObserver<OperationStatusResponse> responseObserver) {
        executeRemove(
                () -> enrollmentDomainService.removeAdmin(request.getAdminId()),
                "Admin " + request.getAdminId() + " archived.",
                responseObserver
        );
    }

    // ==================== Response Mappers ====================

    private StudentProfileResponse toStudentProfileResponse(Student student) {
        List<EnrolledSectionProto> enrolledSections = student.getSections().stream()
                .map(s -> EnrolledSectionProto.newBuilder()
                        .setSectionId(s.getSectionId())
                        .setSubjectId(s.getSubjectId())
                        .setDays(s.getDays())
                        .setStartTime(s.getStartTime().toString())
                        .setEndTime(s.getEndTime().toString())
                        .build())
                .toList();

        return StudentProfileResponse.newBuilder()
                .setStudentId(student.getStudentId())
                .setFirstname(student.getFirstname())
                .setLastname(student.getLastname())
                .addAllEnrolledSections(enrolledSections)
                .addAllSubjectsTaken(student.getSubjectsTaken())
                .build();
    }

    private FacultyProfileResponse toFacultyProfileResponse(Faculty faculty) {
        return FacultyProfileResponse.newBuilder()
                .setFacultyId(faculty.getFacultyId())
                .setFirstname(faculty.getFirstname())
                .setLastname(faculty.getLastname())
                .build();
    }

    private AdminProfileResponse toAdminProfileResponse(Admin admin) {
        return AdminProfileResponse.newBuilder()
                .setAdminId(admin.getAdminId())
                .setFirstname(admin.getFirstname())
                .setLastname(admin.getLastname())
                .build();
    }

    // ==================== Shared Exception Handling ====================

    private <T> void execute(Supplier<T> action, StreamObserver<T> responseObserver) {
        try {
            responseObserver.onNext(action.get());
            responseObserver.onCompleted();
        } catch (StatusRuntimeException e) {
            responseObserver.onError(e.getStatus().asRuntimeException());
        } catch (NoSuchElementException e) {
            responseObserver.onError(Status.NOT_FOUND.withDescription(e.getMessage()).asRuntimeException());
        } catch (IllegalArgumentException e) {
            responseObserver.onError(Status.INVALID_ARGUMENT.withDescription(e.getMessage()).asRuntimeException());
        } catch (IllegalStateException | PrereqMissingException e) {
            responseObserver.onError(Status.FAILED_PRECONDITION.withDescription(e.getMessage()).asRuntimeException());
        } catch (RuntimeException e) {
            responseObserver.onError(Status.FAILED_PRECONDITION.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    private <T> void executeCreate(Supplier<T> action, StreamObserver<T> responseObserver) {
        try {
            responseObserver.onNext(action.get());
            responseObserver.onCompleted();
        } catch (IllegalArgumentException e) {
            responseObserver.onError(Status.INVALID_ARGUMENT.withDescription(e.getMessage()).asRuntimeException());
        } catch (IllegalStateException e) {
            responseObserver.onError(Status.ALREADY_EXISTS.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    private void executeRemove(Runnable action, String successMessage,
                               StreamObserver<OperationStatusResponse> responseObserver) {
        execute(() -> {
            action.run();
            return OperationStatusResponse.newBuilder()
                    .setSuccess(true)
                    .setMessage(successMessage)
                    .build();
        }, responseObserver);
    }


}