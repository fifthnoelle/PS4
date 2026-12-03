package com.suizo.ps4.gradesnode;

import com.suizo.ps4.gradesnode.domain.GradeOutboxEvent;
import com.suizo.ps4.gradesnode.repository.GradeOutboxRepository;
import com.suizo.ps4.grpc.enrollment.EnrollmentServiceGrpc;
import com.suizo.ps4.grpc.enrollment.OperationStatusResponse;
import com.suizo.ps4.grpc.enrollment.RecordCompletedSubjectRequest;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import net.devh.boot.grpc.client.inject.GrpcClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
public class GradeOutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(GradeOutboxRelay.class);

    private final GradeOutboxRepository outboxRepository;

    @GrpcClient("enrollment-service")
    private EnrollmentServiceGrpc.EnrollmentServiceBlockingStub enrollmentStub;

    public GradeOutboxRelay(GradeOutboxRepository outboxRepository) {
        this.outboxRepository = outboxRepository;
    }

    @Scheduled(fixedDelay = 3000)
    public void relayPassedSubjects() {
        List<GradeOutboxEvent> pending = outboxRepository.findTop50ByProcessedFalseOrderByCreatedAtAsc();
        for (GradeOutboxEvent event : pending) {
            if (!deliver(event)) {
                break; // enrollment-node is likely down; retry on next poll
            }
        }
    }

    @Transactional
    protected boolean deliver(GradeOutboxEvent event) {
        try {
            OperationStatusResponse resp = enrollmentStub.recordCompletedSubject(
                    RecordCompletedSubjectRequest.newBuilder()
                            .setStudentId(event.getStudentId())
                            .setSubjectId(event.getSubjectId())
                            .build()
            );
            if (resp.getSuccess()) {
                event.markProcessed();
                outboxRepository.save(event);
                log.info("Synced passed subject {} for student {} to enrollment-node",
                        event.getSubjectId(), event.getStudentId());
                return true;
            }
            event.recordAttempt();
            outboxRepository.save(event);
            return false;
        } catch (StatusRuntimeException e) {
            if (e.getStatus().getCode() == Status.Code.NOT_FOUND) {
                event.markProcessed();
                outboxRepository.save(event);
                return true;
            }
            event.recordAttempt();
            outboxRepository.save(event);
            log.warn("Failed to sync passed subject {} for student {}: {}",
                    event.getSubjectId(), event.getStudentId(), e.getStatus().getCode());
            return false;
        }
    }
}