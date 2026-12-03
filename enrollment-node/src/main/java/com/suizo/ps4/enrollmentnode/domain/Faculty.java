package com.suizo.ps4.enrollmentnode.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import org.hibernate.annotations.SQLRestriction;

import java.util.Objects;

import static org.apache.commons.lang3.StringUtils.isNotBlank;
import static org.apache.commons.lang3.Validate.*;

@Entity
@SQLRestriction("archived = false")
public class Faculty {

    @Id
    @Column(name = "faculty_id")
    private Integer facultyId;

    private String firstname;
    private String lastname;

    @Column(nullable = false)
    private boolean archived = false;

    public Faculty(Integer facultyId, String firstname, String lastname) {
        notNull(facultyId, "facultyNumber can't be null");
        isTrue(facultyId >= 0, "facultyNumber must be non-negative, was: " + facultyId);
        notBlank(firstname, "firstname can't be blank");
        notBlank(lastname, "lastname can't be blank");

        this.facultyId = facultyId;
        this.firstname = firstname;
        this.lastname = lastname;
    }

    public void updateProfile(String firstname, String lastname) {
        validState(!archived, "cannot edit archived faculty %d", facultyId);
        notBlank(firstname, "firstname can't be blank");
        notBlank(lastname, "lastname can't be blank");

        this.firstname = firstname;
        this.lastname = lastname;
    }

    public void archive() {
        validState(!archived, "faculty %d is already archived", facultyId);
        this.archived = true;
    }

    public Integer getFacultyId() {
        return facultyId;
    }
    public String getFirstname() {
        return firstname;
    }
    public String getLastname() {
        return lastname;
    }
    public boolean isArchived() { return archived; }

    @Override
    public String toString() {
        return "Faculty#" + facultyId + (isNotBlank(firstname) || isNotBlank(lastname)
                ? " (" + firstname + " " + lastname + ")" : "");
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Faculty faculty = (Faculty) o;
        return Objects.equals(facultyId, faculty.facultyId);
    }

    @Override
    public int hashCode() {
        return facultyId != null ? facultyId.hashCode() : 0;
    }

    // For JPA only! Do not call!
    protected Faculty() {}

}