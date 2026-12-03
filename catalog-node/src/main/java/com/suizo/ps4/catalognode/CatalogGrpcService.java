package com.suizo.ps4.catalognode;

import com.suizo.ps4.catalognode.domain.*;
import com.suizo.ps4.grpc.catalog.*;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.stub.StreamObserver;
import net.devh.boot.grpc.server.service.GrpcService;

import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.function.Supplier;

@GrpcService
public class CatalogGrpcService extends CatalogServiceGrpc.CatalogServiceImplBase {

    private final CatalogDomainService catalogDomainService;

    public CatalogGrpcService(CatalogDomainService catalogDomainService) {
        this.catalogDomainService = catalogDomainService;
    }

    // ==================== Subject RPCs ====================

    @Override
    public void createSubject(CreateSubjectRequest request, StreamObserver<SubjectResponse> responseObserver) {
        executeCreate(() -> toSubjectResponse(
                catalogDomainService.createSubject(request.getSubjectId(), request.getPrerequisiteIdsList())
        ), responseObserver);
    }

    @Override
    public void getSubject(GetSubjectRequest request, StreamObserver<SubjectResponse> responseObserver) {
        execute(() -> toSubjectResponse(
                catalogDomainService.getActiveSubject(request.getSubjectId())
        ), responseObserver);
    }

    @Override
    public void removeSubject(RemoveSubjectRequest request, StreamObserver<OperationStatusResponse> responseObserver) {
        executeRemove(
                () -> catalogDomainService.removeSubject(request.getSubjectId()),
                "Subject " + request.getSubjectId() + " archived.",
                responseObserver
        );
    }

    @Override
    public void listSubjects(ListSubjectsRequest request, StreamObserver<ListSubjectsResponse> responseObserver) {
        execute(() -> {
            List<SubjectResponse> subjects = catalogDomainService.listActiveSubjects().stream()
                    .map(this::toSubjectResponse)
                    .toList();
            return ListSubjectsResponse.newBuilder().addAllSubjects(subjects).build();
        }, responseObserver);
    }

    // ==================== Room RPCs ====================

    @Override
    public void createRoom(CreateRoomRequest request, StreamObserver<RoomResponse> responseObserver) {
        executeCreate(() -> toRoomResponse(
                catalogDomainService.createRoom(request.getRoomId(), request.getCapacity())
        ), responseObserver);
    }

    @Override
    public void getRoom(GetRoomRequest request, StreamObserver<RoomResponse> responseObserver) {
        execute(() -> toRoomResponse(
                catalogDomainService.getActiveRoom(request.getRoomId())
        ), responseObserver);
    }

    @Override
    public void removeRoom(RemoveRoomRequest request, StreamObserver<OperationStatusResponse> responseObserver) {
        executeRemove(
                () -> catalogDomainService.removeRoom(request.getRoomId()),
                "Room " + request.getRoomId() + " archived.",
                responseObserver
        );
    }

    @Override
    public void listRooms(ListRoomsRequest request, StreamObserver<ListRoomsResponse> responseObserver) {
        execute(() -> {
            List<RoomResponse> rooms = catalogDomainService.listActiveRooms().stream()
                    .map(this::toRoomResponse)
                    .toList();
            return ListRoomsResponse.newBuilder().addAllRooms(rooms).build();
        }, responseObserver);
    }

    // ==================== Section RPCs ====================

    @Override
    public void createSection(CreateSectionRequest request, StreamObserver<SectionResponse> responseObserver) {
        executeCreate(() -> toSectionResponse(
                catalogDomainService.createSection(
                        request.getSectionId(),
                        request.getSubjectId(),
                        fromScheduleProto(request.getSchedule()),
                        request.getRoomId(),
                        request.getFacultyId()
                )
        ), responseObserver);
    }

    @Override
    public void editSection(EditSectionRequest request, StreamObserver<SectionResponse> responseObserver) {
        execute(() -> toSectionResponse(
                catalogDomainService.editSection(
                        request.getSectionId(),
                        request.getSubjectId(),
                        fromScheduleProto(request.getSchedule()),
                        request.getRoomId(),
                        request.getFacultyId()
                )
        ), responseObserver);
    }

    @Override
    public void removeSection(RemoveSectionRequest request, StreamObserver<OperationStatusResponse> responseObserver) {
        executeRemove(
                () -> catalogDomainService.removeSection(request.getSectionId()),
                "Section " + request.getSectionId() + " archived.",
                responseObserver
        );
    }

    @Override
    public void getSectionDetails(GetSectionRequest request, StreamObserver<SectionResponse> responseObserver) {
        execute(() -> toSectionResponse(
                catalogDomainService.getActiveSection(request.getSectionId())
        ), responseObserver);
    }

    @Override
    public void listSections(ListSectionsRequest request, StreamObserver<ListSectionsResponse> responseObserver) {
        execute(() -> {
            List<SectionResponse> sections = catalogDomainService.listActiveSections().stream()
                    .map(this::toSectionResponse)
                    .toList();
            return ListSectionsResponse.newBuilder().addAllSections(sections).build();
        }, responseObserver);
    }

    @Override
    public void getSectionsByFaculty(GetSectionsByFacultyRequest request, StreamObserver<ListSectionsResponse> responseObserver) {
        execute(() -> {
            List<SectionResponse> sections = catalogDomainService.getSectionsByFaculty(request.getFacultyId()).stream()
                    .map(this::toSectionResponse)
                    .toList();
            return ListSectionsResponse.newBuilder().addAllSections(sections).build();
        }, responseObserver);
    }

    // ==================== Seat RPCs ====================

    @Override
    public void reserveSeat(SeatRequest request, StreamObserver<SeatResponse> responseObserver) {
        try {
            Section section = catalogDomainService.reserveSeat(request.getSectionId(), request.getStudentId());
            responseObserver.onNext(SeatResponse.newBuilder()
                    .setSuccess(true)
                    .setNumberOfStudents(section.getNumberOfStudents())
                    .setRoomCapacity(section.getRoom().getCapacity())
                    .setMessage("Seat reserved in section " + section.getSectionId())
                    .build());
            responseObserver.onCompleted();
        } catch (NoSuchElementException e) {
            responseObserver.onError(Status.NOT_FOUND.withDescription(e.getMessage()).asRuntimeException());
        } catch (CapacityException | IllegalStateException e) {
            responseObserver.onNext(SeatResponse.newBuilder()
                    .setSuccess(false)
                    .setMessage(e.getMessage())
                    .build());
            responseObserver.onCompleted();
        }
    }

    @Override
    public void releaseSeat(SeatRequest request, StreamObserver<SeatResponse> responseObserver) {
        try {
            Section section = catalogDomainService.releaseSeat(request.getSectionId(), request.getStudentId());
            responseObserver.onNext(SeatResponse.newBuilder()
                    .setSuccess(true)
                    .setNumberOfStudents(section.getNumberOfStudents())
                    .setRoomCapacity(section.getRoom().getCapacity())
                    .setMessage("Seat released in section " + section.getSectionId())
                    .build());
            responseObserver.onCompleted();
        } catch (NoSuchElementException e) {
            responseObserver.onError(Status.NOT_FOUND.withDescription(e.getMessage()).asRuntimeException());
        } catch (IllegalStateException e) {
            responseObserver.onNext(SeatResponse.newBuilder()
                    .setSuccess(false)
                    .setMessage(e.getMessage())
                    .build());
            responseObserver.onCompleted();
        }
    }

    // ==================== Mappers ====================

    private RoomResponse toRoomResponse(Room room) {
        return RoomResponse.newBuilder()
                .setRoomId(room.getRoomId())
                .setCapacity(room.getCapacity())
                .build();
    }

    private SubjectResponse toSubjectResponse(Subject subject) {
        return SubjectResponse.newBuilder()
                .setSubjectId(subject.getSubjectId())
                .addAllPrerequisiteIds(subject.getPrerequisiteIds())
                .build();
    }

    private SectionResponse toSectionResponse(Section section) {
        return SectionResponse.newBuilder()
                .setSectionId(section.getSectionId())
                .setSubjectId(section.getSubject().getSubjectId())
                .addAllPrerequisiteIds(section.getSubject().getPrerequisiteIds())
                .setSchedule(toScheduleProto(section.getSchedule()))
                .setRoomId(section.getRoom().getRoomId())
                .setRoomCapacity(section.getRoom().getCapacity())
                .setFacultyId(section.getFacultyId())
                .setNumberOfStudents(section.getNumberOfStudents())
                .build();
    }

    private Schedule fromScheduleProto(ScheduleProto proto) {
        if (proto == null || proto.getDays() == DaysProto.DAYS_UNSPECIFIED) {
            throw new IllegalArgumentException("Valid schedule days (MTH, TF, WS) are required.");
        }
        Days days = Days.valueOf(proto.getDays().name());
        LocalTime start = LocalTime.parse(proto.getStartTime());
        LocalTime end = LocalTime.parse(proto.getEndTime());
        return new Schedule(days, new Period(start, end));
    }

    private ScheduleProto toScheduleProto(Schedule schedule) {
        return ScheduleProto.newBuilder()
                .setDays(DaysProto.valueOf(schedule.getDays().name()))
                .setStartTime((schedule.getPeriod()).getStartTime().toString())
                .setEndTime((schedule.getPeriod()).getEndTime().toString())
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
        } catch (IllegalArgumentException | DateTimeParseException e) {
            responseObserver.onError(Status.INVALID_ARGUMENT.withDescription(e.getMessage()).asRuntimeException());
        } catch (RuntimeException e) {
            // Catches IllegalStateException, ScheduleConflictException, CapacityException
            responseObserver.onError(Status.FAILED_PRECONDITION.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    private <T> void executeCreate(Supplier<T> action, StreamObserver<T> responseObserver) {
        try {
            responseObserver.onNext(action.get());
            responseObserver.onCompleted();
        } catch (StatusRuntimeException e) {
            responseObserver.onError(e.getStatus().asRuntimeException());
        } catch (NoSuchElementException e) {
            responseObserver.onError(Status.NOT_FOUND.withDescription(e.getMessage()).asRuntimeException());
        } catch (IllegalArgumentException | DateTimeParseException e) {
            responseObserver.onError(Status.INVALID_ARGUMENT.withDescription(e.getMessage()).asRuntimeException());
        } catch (IllegalStateException e) {
            responseObserver.onError(Status.ALREADY_EXISTS.withDescription(e.getMessage()).asRuntimeException());
        } catch (RuntimeException e) {
            // Catches ScheduleConflictException during createSection
            responseObserver.onError(Status.FAILED_PRECONDITION.withDescription(e.getMessage()).asRuntimeException());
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