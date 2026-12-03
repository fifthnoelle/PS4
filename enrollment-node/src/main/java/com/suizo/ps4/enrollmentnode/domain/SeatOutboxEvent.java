package com.suizo.ps4.enrollmentnode.domain;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(
        name = "seat_outbox_events",
        indexes = {
                @Index(name = "idx_outbox_pending", columnList = "processed, created_at"),
                @Index(name = "idx_outbox_student_section", columnList = "student_id, section_id, processed")
        }
)
public class SeatOutboxEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_type", nullable = false, length = 32)
    private String eventType;

    @Column(name = "student_id", nullable = false)
    private int studentId;

    @Column(name = "section_id", nullable = false, length = 50)
    private String sectionId;

    @Column(nullable = false)
    private boolean processed = false;

    @Column(nullable = false)
    private int attempts = 0;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "last_attempt_at")
    private Instant lastAttemptAt;

    protected SeatOutboxEvent() {}

    public SeatOutboxEvent(String eventType, int studentId, String sectionId) {
        this.eventType = eventType;
        this.studentId = studentId;
        this.sectionId = sectionId;
        this.createdAt = Instant.now();
    }

    public void markProcessed() {
        this.processed = true;
        this.lastAttemptAt = Instant.now();
    }

    public void recordAttempt() {
        this.attempts++;
        this.lastAttemptAt = Instant.now();
    }

    public Long getId() { return id; }
    public String getEventType() { return eventType; }
    public int getStudentId() { return studentId; }
    public String getSectionId() { return sectionId; }
    public boolean isProcessed() { return processed; }
    public int getAttempts() { return attempts; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getLastAttemptAt() { return lastAttemptAt; }
}