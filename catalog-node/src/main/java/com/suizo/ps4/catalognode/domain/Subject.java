package com.suizo.ps4.catalognode.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.SQLRestriction;

import java.util.*;
import java.util.stream.Collectors;

import static org.apache.commons.lang3.StringUtils.isAlphanumeric;
import static org.apache.commons.lang3.Validate.*;



@Entity
@SQLRestriction("archived = false")
public class Subject {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "subject_id", nullable = false)
    private String subjectId;

    @ManyToMany(fetch = FetchType.EAGER)
    private Set<Subject> prerequisites = new HashSet<>();

    @Column(nullable = false)
    private boolean archived = false;

    public Subject(String subjectId, Collection<Subject> prerequisites) {
        notBlank(subjectId);
        notNull(prerequisites, "prerequisites can't be null");
        isTrue(isAlphanumeric(subjectId), "subjectId must be alphanumeric, was: " + subjectId);

        this.subjectId = subjectId;
        this.prerequisites.addAll(prerequisites);
        this.prerequisites.removeIf(Objects::isNull);

        for (Subject prereq : this.prerequisites) {
            isTrue(!prereq.isArchived(), "cannot add archived prerequisite: " + prereq.getSubjectId());
        }
    }

    public Subject(String subjectId) {
        this(subjectId, Collections.emptyList());
    }

    public void archive() {
        validState(!archived, "subject %s is already archived", subjectId);
        this.archived = true;
    }


    public String getSubjectId() {
        return subjectId;
    }

    public boolean isArchived() {
        return archived;
    }

    public Set<Subject> getPrerequisites() {
        return Collections.unmodifiableSet(prerequisites);
    }

    public Set<String> getPrerequisiteIds() {
        return prerequisites.stream()
                .map(Subject::getSubjectId)
                .collect(Collectors.toSet());
    }


    public void checkPrereqsIds(Collection<String> subjectsTakenIds) throws Throwable {

        notNull(subjectsTakenIds, "subjectsTakenIds can't be null");
        Set<String> taken = new HashSet<>(subjectsTakenIds);
        Set<String> required = getPrerequisiteIds();


        if (!taken.containsAll(required)) {
            required.removeAll(taken);
            throw new IllegalStateException("missing prereqs: " + required);
        }

    }


    @Override
    public String toString() {
        return subjectId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;

        Subject subject = (Subject) o;

        return Objects.equals(subjectId, subject.subjectId);
    }

    @Override
    public int hashCode() {
        return subjectId != null ? subjectId.hashCode() : 0;
    }

    // For JPA only! Do not call!
    protected Subject() {}
}