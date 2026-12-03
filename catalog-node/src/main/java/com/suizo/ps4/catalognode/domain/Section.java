package com.suizo.ps4.catalognode.domain;

import org.hibernate.annotations.*;

import jakarta.persistence.*;
import jakarta.persistence.Entity;
import java.util.*;
import java.util.concurrent.locks.*;

import static org.apache.commons.lang3.StringUtils.*;
import static org.apache.commons.lang3.Validate.*;

@Entity
@SQLRestriction("archived = false")
public class Section {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "section_id", nullable = false)
    private String sectionId;

    @ManyToOne(optional = false)
    private Subject subject;

    @Embedded
    private Schedule schedule;

    @ManyToOne(optional = false)
    private Room room;

    @Column(name = "faculty_id", nullable = false)
    private Integer facultyId;
    private int numberOfStudents = 0;

    @Column(nullable = false)
    private boolean archived = false;

    @Version
    @ColumnDefault("0")
    private int version = 0;

    @Transient
    private final ReentrantLock lock = new ReentrantLock();

    public Section(String sectionId, Subject subject, Schedule schedule, Room room, Integer facultyId) {
        notBlank(sectionId,
                "sectionId can't be null, empty or whitespace ");
        isTrue(isAlphanumeric(sectionId),
                "sectionId must be alphanumeric, was: "
                        + sectionId);
        notNull(subject, "subject can't be null");
        notNull(schedule, "schedule can't be null");
        notNull(room, "room can't be null");
        notNull(facultyId, "instructor can't be null");
        isTrue(facultyId >= 0, "facultyNumber must be non-negative, was: " + facultyId);
        isTrue(!subject.isArchived(), "cannot create section with archived subject: " + subject.getSubjectId());
        isTrue(!room.isArchived(), "cannot create section in archived room: " + room.getRoomId());


        this.sectionId = sectionId;
        this.subject = subject;
        this.schedule = schedule;
        this.facultyId = facultyId;
        this.room = room;

        room.addSection(this);

    }

    public Section(String sectionId, Subject subject, Schedule schedule, Room room, int numberOfStudents, Integer facultyId) {
        this(sectionId, subject, schedule, room, facultyId);
        isTrue(numberOfStudents >= 0,
                "numberOfStudents must be non-negative, was: " + numberOfStudents);
        this.numberOfStudents = numberOfStudents;
    }

    public void updateDetails(Subject newSubject, Schedule newSchedule, Room newRoom, Integer newFacultyId) {
        validState(!archived, "cannot edit archived section: %s", sectionId);
        notNull(newSubject, "subject can't be null");
        notNull(newSchedule, "schedule can't be null");
        notNull(newRoom, "room can't be null");
        notNull(newFacultyId, "facultyId can't be null");
        isTrue(newFacultyId >= 0, "facultyId must be non-negative");
        isTrue(!newSubject.isArchived(), "cannot assign archived subject: " + newSubject.getSubjectId());
        isTrue(!newRoom.isArchived(), "cannot assign archived room: " + newRoom.getRoomId());
        isTrue(numberOfStudents <= newRoom.getCapacity(),
                "new room capacity (" + newRoom.getCapacity() + ") is less than enrolled students (" + numberOfStudents + ")");

        // Validate room schedule before mutating
        newRoom.checkScheduleConflict(this, newSchedule);

        if (!this.room.equals(newRoom)) {
            this.room.removeSection(this);
        }
        this.subject = newSubject;
        this.schedule = newSchedule;
        this.room = newRoom;
        this.facultyId = newFacultyId;
        newRoom.addSection(this);
    }

    public void archive() {
        validState(!archived, "section %s is already archived", sectionId);
        validState(numberOfStudents == 0,
                "cannot archive section %s with %d enrolled students", sectionId, numberOfStudents);
        this.archived = true;
    }

    public void checkForScheduleConflict(Section other) {
        this.schedule.checkOverlap(other.schedule);
    }

    public void reserveSeat() {
        lock();
        try {
            validState(!archived, "cannot reserve seat in archived section: %s", sectionId);
            room.checkIfAtOrOverCapacity(numberOfStudents);
            incrementNumberOfStudents();
        } finally {
            unlock();
        }
    }

    public void releaseSeat() {
        lock();
        try {
            if (numberOfStudents > 0) {
                decrementNumberOfStudents();
            }
        } finally {
            unlock();
        }
    }

    void checkSameSubject(Section other) {
        if (this.subject.equals(other.subject)) {
            throw new SameSubjectException("This section " + this + " & other section " + other +
                    " have same subject of " + subject);
        }
    }


    void incrementNumberOfStudents() {
        room.checkIfAtOrOverCapacity(numberOfStudents);
        numberOfStudents++;
    }

    void decrementNumberOfStudents() {
        numberOfStudents--;
    }

    /** Locks this object's ReentrantLock **/
    void lock() {
        lock.lock();
    }

    /** Unlock this object's ReentrantLock **/
    void unlock() {
        lock.unlock();
    }


    public String getSectionId() { return sectionId; }
    public Subject getSubject() { return subject; }
    public Schedule getSchedule() { return schedule; }
    public Room getRoom() { return room; }
    public int getFacultyId() { return facultyId; }
    public int getNumberOfStudents() { return numberOfStudents; }
    public boolean isArchived() { return archived; }

    @Override
    public String toString() {
        return sectionId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;

        Section section = (Section) o;

        return Objects.equals(sectionId, section.sectionId);
    }

    @Override
    public int hashCode() {
        return sectionId != null ? sectionId.hashCode() : 0;
    }

    // For JPA only. Do not call!
    protected Section() {}

}
