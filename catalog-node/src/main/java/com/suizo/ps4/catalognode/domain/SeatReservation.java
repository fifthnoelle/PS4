package com.suizo.ps4.catalognode.domain;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(
        name = "seat_reservations",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_seat_res_section_student",
                columnNames = {"section_id", "student_id"}
        )
)
public class SeatReservation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "section_id", nullable = false, updatable = false)
    private String sectionId;

    @Column(name = "student_id", nullable = false, updatable = false)
    private int studentId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected SeatReservation() {}

    public SeatReservation(String sectionId, int studentId) {
        this.sectionId = sectionId;
        this.studentId = studentId;
        this.createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public String getSectionId() { return sectionId; }
    public int getStudentId() { return studentId; }
    public Instant getCreatedAt() { return createdAt; }
}