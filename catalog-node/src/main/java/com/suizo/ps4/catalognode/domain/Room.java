package com.suizo.ps4.catalognode.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.SQLRestriction;

import java.util.*;

import static org.apache.commons.lang3.StringUtils.*;
import static org.apache.commons.lang3.Validate.*;

@Entity
@Table(name = "room")
@SQLRestriction("archived = false")
public class Room {

    @Version
    @ColumnDefault("0")
    private int version = 0;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "room_id", nullable = false)
    private String roomId;

    @Column(nullable = false)
    private int capacity;

    @Column(nullable = false)
    private boolean archived = false;

    @OneToMany(mappedBy = "room")
    private final Collection<Section> sections = new HashSet<>();



    public Room(String roomId, int capacity, Collection<Section> sections) {
        notBlank(roomId);
        isTrue(isAlphanumeric(roomId), "roomName must be alphanumeric, was: " + roomId);
        isTrue(capacity > 0, "capacity must be greater than zero, was: " + capacity);
        notNull(sections, "sections can't be null");

        this.roomId = roomId;
        this.capacity = capacity;
        this.sections.addAll(sections);
        this.sections.removeIf(Objects::isNull);
    }

    public Room(String roomId, int capacity) {
        this(roomId, capacity, Collections.emptyList());
    }

    public void checkIfAtOrOverCapacity(int occupancy) {
        isTrue(occupancy >= 0, "occupancy must be non-negative, was: " + occupancy);
        if (occupancy >= capacity) {
            throw new CapacityException("at or over capacity of " + capacity + "  at occupancy of " + occupancy);
        }
    }

    public void checkScheduleConflict(Section candidateSection, Schedule candidateSchedule) {
        notNull(candidateSection, "candidateSection can't be null");
        notNull(candidateSchedule, "candidateSchedule can't be null");
        validState(!archived, "room %s is archived and cannot be scheduled", roomId);

        sections.stream()
                .filter(curr -> !curr.isArchived())
                .filter(curr -> !curr.equals(candidateSection))
                .forEach(curr -> curr.getSchedule().checkOverlap(candidateSchedule));
    }

    public void addSection(Section newSection) {
        notNull(newSection, "newSection can't be null");
        checkScheduleConflict(newSection, newSection.getSchedule());
        sections.add(newSection);
    }

    public void removeSection(Section section) {
        sections.remove(section);
    }

    public void archive() {
        validState(!archived, "room %s is already archived", roomId);
        boolean hasActiveSections = sections.stream().anyMatch(s -> !s.isArchived());
        validState(!hasActiveSections, "cannot archive room %s while active sections are assigned to it", roomId);
        this.archived = true;
    }

    public String getRoomId() { return roomId; }
    public int getCapacity() { return capacity; }
    public boolean isArchived() { return archived; }

    @Override
    public String toString() {
        return roomId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;

        Room room = (Room) o;

        return Objects.equals(roomId, room.roomId);
    }

    @Override
    public int hashCode() {
        return roomId != null ? roomId.hashCode() : 0;
    }

    // For JPA only! Do not call!
    protected Room() {}
}
