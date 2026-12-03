package com.suizo.ps4.gradesnode;

import com.suizo.ps4.gradesnode.domain.Grade;
import com.suizo.ps4.gradesnode.GradeDomainService;
import com.suizo.ps4.grpc.grades.*;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.stub.StreamObserver;
import net.devh.boot.grpc.server.service.GrpcService;

import java.util.List;

@GrpcService
public class GradesGrpcService extends GradesServiceGrpc.GradesServiceImplBase {

    private final GradeDomainService gradeDomainService;

    public GradesGrpcService(GradeDomainService gradeDomainService) {
        this.gradeDomainService = gradeDomainService;
    }

    @Override
    public void getStudentGrades(GetGradesRequest request, StreamObserver<ListGradesResponse> responseObserver) {
        try {
            List<GradeResponse> grades = gradeDomainService.getStudentGrades(request.getStudentNumber())
                    .stream()
                    .map(this::toGradeResponse)
                    .toList();

            responseObserver.onNext(ListGradesResponse.newBuilder().addAllGrades(grades).build());
            responseObserver.onCompleted();
        } catch (IllegalArgumentException e) {
            responseObserver.onError(Status.INVALID_ARGUMENT.withDescription(e.getMessage()).asRuntimeException());
        } catch (StatusRuntimeException e) {
            responseObserver.onError(e);
        } catch (Exception e) {
            responseObserver.onError(Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void getSectionGrades(GetSectionGradesRequest request, StreamObserver<ListGradesResponse> responseObserver) {
        try {
            List<GradeResponse> grades = gradeDomainService.getSectionGrades(request.getSectionId())
                    .stream()
                    .map(this::toGradeResponse)
                    .toList();

            responseObserver.onNext(ListGradesResponse.newBuilder().addAllGrades(grades).build());
            responseObserver.onCompleted();
        } catch (IllegalArgumentException e) {
            responseObserver.onError(Status.INVALID_ARGUMENT.withDescription(e.getMessage()).asRuntimeException());
        } catch (StatusRuntimeException e) {
            responseObserver.onError(e);
        } catch (Exception e) {
            responseObserver.onError(Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void uploadGrade(UploadGradeRequest request, StreamObserver<GradeResponse> responseObserver) {
        try {
            Grade saved = gradeDomainService.uploadGrade(
                    request.getStudentNumber(),
                    request.getSubjectId(),
                    request.getSectionId(),
                    request.getFacultyId(),
                    request.getGradeValue()
            );

            responseObserver.onNext(toGradeResponse(saved));
            responseObserver.onCompleted();
        } catch (IllegalArgumentException e) {
            responseObserver.onError(Status.INVALID_ARGUMENT.withDescription(e.getMessage()).asRuntimeException());
        } catch (StatusRuntimeException e) {
            responseObserver.onError(e);
        } catch (Exception e) {
            responseObserver.onError(Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    private GradeResponse toGradeResponse(Grade g) {
        return GradeResponse.newBuilder()
                .setGradeId(g.getId())
                .setStudentId(g.getStudentId())
                .setSectionId(g.getSectionId())
                .setSubjectId(g.getSubjectId())
                .setFacultyId(g.getFacultyId())
                .setGrade(g.getGrade())
                .build();
    }
}