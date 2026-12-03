package com.suizo.ps4.enrollmentnode.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.SQLRestriction;

import java.util.*;
import static org.apache.commons.lang3.Validate.*;



@Entity
@SQLRestriction("archived = false")
public class Student {

    @Id
    @Column(name = "student_id")
    private int studentId;

    private String firstname;
    private String lastname;

    @Column(nullable = false)
    private boolean archived = false;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "student_enrolled_sections", joinColumns = @JoinColumn(name = "student_number"))
    private Set<EnrolledSection> sections = new HashSet<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "student_subjects_taken", joinColumns = @JoinColumn(name = "student_number"))
    @Column(name = "subject_id")
    private Set<String> subjectsTaken = new HashSet<>();

    public Student(int studentId, String firstname, String lastname, Collection<EnrolledSection> sections, Collection<String> subjectsTaken) {
        isTrue (studentId >= 0,
                "studentId can't be negative, was: " + studentId);
        notBlank(firstname, "firstname can't be blank");
        notBlank(lastname, "lastname can't be blank");
        notNull(sections, "sections can't be null");
        notNull(subjectsTaken, "subjectsTaken can't be null");

        this.studentId = studentId;
        this.firstname = firstname;
        this.lastname = lastname;
        this.sections.addAll(sections);
        this.sections.removeIf(Objects::isNull);
        this.subjectsTaken.addAll(subjectsTaken);
        this.subjectsTaken.removeIf(Objects::isNull);
    }

    public Student(int studentId, String firstname, String lastname) {
        this(studentId, firstname, lastname, Collections.emptyList(), Collections.emptyList());
    }

    public void enlist(EnrolledSection newSection, Collection<String> requiredPrereqIds) {
        validState(!archived, "archived student %d cannot enlist", studentId);
        notNull(newSection,"section can't be null") ;
        notNull(requiredPrereqIds, "requiredPrereqIds can't be null");

        sections.forEach(curr -> {
            curr.checkForScheduleConflict(newSection);
            curr.checkSameSubject(newSection);
        } );

        Set<String> missing = new HashSet<>(requiredPrereqIds);

        missing.removeAll(subjectsTaken);

        if (!missing.isEmpty()) {
            throw new PrereqMissingException("missing prereqs: " + missing);
        }

        sections.add(newSection);
    }

    public boolean cancel(String sectionId) {
        validState(!archived, "archived student %d cannot drop sections", studentId);
        notBlank(sectionId, "sectionId can't be blank");
        return sections.removeIf(s -> s.getSectionId().equals(sectionId));
    }


    public void updateProfile(String firstname, String lastname, Collection<String> newSubjectsTaken) {
        validState(!archived, "cannot edit archived student %d", studentId);
        notBlank(firstname, "firstname can't be blank");
        notBlank(lastname, "lastname can't be blank");

        this.firstname = firstname;
        this.lastname = lastname;
        if (newSubjectsTaken != null) {
            this.subjectsTaken.clear();
            this.subjectsTaken.addAll(newSubjectsTaken);
            this.subjectsTaken.removeIf(Objects::isNull);
        }
    }

    public void archive() {
        validState(!archived, "student %d is already archived", studentId);
        validState(sections.isEmpty(),
                "cannot archive student %d while enrolled in %d active section(s)", studentId, sections.size());
        this.archived = true;
    }

    public boolean recordCompletedSubject(String subjectId) {
        validState(!archived, "archived student %d cannot record completed subjects", studentId);
        notBlank(subjectId, "subjectId can't be blank");
        return this.subjectsTaken.add(subjectId.trim().toUpperCase());
    }

    public int getStudentId() { return studentId; }
    public String getFirstname() { return firstname; }
    public String getLastname() { return lastname; }
    public boolean isArchived() { return archived; }
    public Set<EnrolledSection> getSections() { return Collections.unmodifiableSet(sections); }
    public Set<String> getSubjectsTaken() { return Collections.unmodifiableSet(subjectsTaken); }


    @Override
    public String toString() {
        return "Student# " + studentId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;

        Student student = (Student) o;

        return studentId == student.studentId;
    }

    @Override
    public int hashCode() {
        return studentId;
    }

    // For JPA only. Do not call!
    protected Student() {}

}
