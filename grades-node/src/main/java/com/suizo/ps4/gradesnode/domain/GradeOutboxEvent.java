package com.suizo.ps4.gradesnode.domain;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(
        name = "grade_outbox_events",
        indexes = @Index(name = "idx_grade_outbox_pending", columnList = "processed, created_at")
)
public class GradeOutboxEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "student_id", nullable = false)
    private int studentId;

    @Column(name = "subject_id", nullable = false, length = 50)
    private String subjectId;

    @Column(nullable = false)
    private boolean processed = false;

    @Column(nullable = false)
    private int attempts = 0;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "last_attempt_at")
    private Instant lastAttemptAt;

    protected GradeOutboxEvent() {}

    public GradeOutboxEvent(int studentId, String subjectId) {
        this.studentId = studentId;
        this.subjectId = subjectId;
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
    public int getStudentId() { return studentId; }
    public String getSubjectId() { return subjectId; }
    public boolean isProcessed() { return processed; }
    public int getAttempts() { return attempts; }
}