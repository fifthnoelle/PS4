package com.suizo.ps4.gradesnode.domain;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.Objects;
import java.util.Set;

import static org.apache.commons.lang3.Validate.*;

@Entity
//@Table(
//        name = "grades",
//        uniqueConstraints = {
//                @UniqueConstraint(
//                        name = "uk_grades_student_section",
//                        columnNames = {"student_id", "section_id"}
//                )
//        },
//        indexes = {
//                @Index(name = "idx_grades_student_id", columnList = "student_id"),
//                @Index(name = "idx_grades_section_id", columnList = "section_id")
//        }
//)
@Table(name = "grades",
        uniqueConstraints = @UniqueConstraint(columnNames = {"student_id", "section_id"}))
public class Grade {

    private static final Set<Double> VALID_GRADES = Set.of(
            1.0, 1.25, 1.5, 1.75, 2.0, 2.25, 2.5, 2.75, 3.0, 4.0, 5.0
    );

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "student_id", nullable = false, updatable = false)
    private Integer studentId;

    @Column(name = "faculty_id", nullable = false)
    private Integer facultyId;

    @Column(name = "section_id", nullable = false, updatable = false, length = 50)
    private String sectionId;

    @Column(name = "subject_id", nullable = false, updatable = false, length = 50)
    private String subjectId;

    @Column(name = "grade", nullable = false)
    private Double grade;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Grade() {}

    public Grade(Integer studentId, Integer facultyId, String sectionId, String subjectId, Double grade) {
        notNull(studentId, "Student ID cannot be null");
        isTrue(studentId > 0, "Student ID must be positive");
        notNull(facultyId, "Faculty ID cannot be null");
        isTrue(facultyId > 0, "Faculty ID must be positive");
        notBlank(sectionId, "Section ID cannot be blank");
        notBlank(subjectId, "Subject ID cannot be blank");
        validateGrade(grade);

        this.studentId = studentId;
        this.facultyId = facultyId;
        this.sectionId = sectionId.trim().toUpperCase();
        this.subjectId = subjectId.trim().toUpperCase();
        this.grade = grade;
    }

    public void updateGrade(Double newGrade, Integer updatedByFacultyId) {
        notNull(updatedByFacultyId, "Faculty ID cannot be null");
        isTrue(updatedByFacultyId > 0, "Faculty ID must be positive");
        validateGrade(newGrade);

        this.grade = newGrade;
        this.facultyId = updatedByFacultyId;
    }

    private static void validateGrade(Double grade) {
        notNull(grade, "Grade cannot be null");
        isTrue(VALID_GRADES.contains(grade), "Invalid grade: %s. Allowed values: %s", grade, VALID_GRADES);
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public Integer getStudentId() { return studentId; }
    public Integer getFacultyId() { return facultyId; }
    public String getSectionId() { return sectionId; }
    public String getSubjectId() { return subjectId; }
    public Double getGrade() { return grade; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Grade other)) return false;
        return Objects.equals(getStudentId(), other.getStudentId())
                && Objects.equals(getSectionId(), other.getSectionId());
    }

    @Override
    public int hashCode() {
        return Objects.hash(getStudentId(), getSectionId());
    }

    @Override
    public String toString() {
        return "Grade{id=%d, studentId=%d, sectionId='%s', subjectId='%s', facultyId=%d, grade=%s}"
                .formatted(id, studentId, sectionId, subjectId, facultyId, grade);
    }
}