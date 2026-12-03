package com.suizo.ps4.enrollmentnode;

import com.suizo.ps4.enrollmentnode.domain.SeatOutboxEvent;
import com.suizo.ps4.enrollmentnode.repositories.SeatOutboxRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SeatOutboxService {

    public static final String EVENT_RELEASE_SEAT = "RELEASE_SEAT";

    private final SeatOutboxRepository outboxRepository;

    public SeatOutboxService(SeatOutboxRepository outboxRepository) {
        this.outboxRepository = outboxRepository;
    }

    /** Joins the caller's transaction (used in dropSection so drop + outbox insert are atomic). */
    @Transactional(propagation = Propagation.REQUIRED)
    public void enqueueReleaseInCurrentTx(int studentId, String sectionId) {
        outboxRepository.save(new SeatOutboxEvent(EVENT_RELEASE_SEAT, studentId, sectionId));
    }

    /** Commits in an independent transaction (survives rollback during enlistStudent compensation). */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void enqueueReleaseInNewTx(int studentId, String sectionId) {
        outboxRepository.save(new SeatOutboxEvent(EVENT_RELEASE_SEAT, studentId, sectionId));
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markProcessed(Long eventId) {
        outboxRepository.findById(eventId).ifPresent(event -> {
            event.markProcessed();
            outboxRepository.save(event);
        });
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordAttempt(Long eventId) {
        outboxRepository.findById(eventId).ifPresent(event -> {
            event.recordAttempt();
            outboxRepository.save(event);
        });
    }
}