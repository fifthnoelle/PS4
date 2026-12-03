package com.suizo.ps4.enrollmentnode;

import com.suizo.ps4.enrollmentnode.domain.SeatOutboxEvent;
import com.suizo.ps4.enrollmentnode.repositories.SeatOutboxRepository;
import com.suizo.ps4.grpc.catalog.CatalogServiceGrpc;
import com.suizo.ps4.grpc.catalog.SeatRequest;
import com.suizo.ps4.grpc.catalog.SeatResponse;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import net.devh.boot.grpc.client.inject.GrpcClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class SeatOutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(SeatOutboxRelay.class);

    private final SeatOutboxRepository outboxRepository;
    private final SeatOutboxService outboxService;

    @GrpcClient("catalog-node")
    private CatalogServiceGrpc.CatalogServiceBlockingStub catalogStub;

    public SeatOutboxRelay(SeatOutboxRepository outboxRepository, SeatOutboxService outboxService) {
        this.outboxRepository = outboxRepository;
        this.outboxService = outboxService;
    }

    @Scheduled(fixedDelay = 3000)
    public void relayPendingEvents() {
        List<SeatOutboxEvent> pending = outboxRepository.findTop50ByProcessedFalseOrderByCreatedAtAsc();
        for (SeatOutboxEvent event : pending) {
            boolean delivered = deliver(event);
            if (!delivered) {
                // catalog-node is likely still unavailable; wait for the next poll cycle
                break;
            }
        }
    }

    /**
     * Drains any pending RELEASE_SEAT events for (studentId, sectionId) before a new reserveSeat call
     * so an older queued drop cannot cancel a fresh enlistment.
     */
    public void drainForStudentSection(int studentId, String sectionId) {
        List<SeatOutboxEvent> pending = outboxRepository
                .findByStudentIdAndSectionIdAndProcessedFalseOrderByCreatedAtAsc(studentId, sectionId);
        for (SeatOutboxEvent event : pending) {
            if (!deliver(event)) {
                throw new IllegalStateException(
                        "Cannot enlist right now: pending seat release for section " + sectionId + " is still syncing."
                );
            }
        }
    }

    private boolean deliver(SeatOutboxEvent event) {
        try {
            SeatResponse response = catalogStub.releaseSeat(
                    SeatRequest.newBuilder()
                            .setSectionId(event.getSectionId())
                            .setStudentId(event.getStudentId())
                            .build()
            );
            if (response.getSuccess()) {
                outboxService.markProcessed(event.getId());
                log.info("Outbox delivered {} for student {} section {}",
                        event.getEventType(), event.getStudentId(), event.getSectionId());
                return true;
            }
            outboxService.recordAttempt(event.getId());
            return false;
        } catch (StatusRuntimeException e) {
            if (e.getStatus().getCode() == Status.Code.NOT_FOUND) {
                // Section no longer exists; mark processed so this event does not retry forever
                outboxService.markProcessed(event.getId());
                return true;
            }
            outboxService.recordAttempt(event.getId());
            log.warn("Outbox delivery failed for event {} ({}): {}",
                    event.getId(), e.getStatus().getCode(), e.getStatus().getDescription());
            return false;
        }
    }
}