package com.suizo.ps4.enrollmentnode.domain;

import jakarta.persistence.Embeddable;
import java.time.LocalTime;
import java.util.Objects;

import static org.apache.commons.lang3.Validate.*;

@Embeddable
public class EnrolledSection {
    private String sectionId;
    private String subjectId;
    private String days; // e.g., "MTH", "TF", "WS"
    private LocalTime startTime;
    private LocalTime endTime;

    public EnrolledSection(String sectionId, String subjectId, String days, LocalTime startTime, LocalTime endTime) {
        notBlank(sectionId, "sectionId can't be blank");
        notBlank(subjectId, "subjectId can't be blank");
        notBlank(days, "days can't be blank");
        notNull(startTime, "startTime can't be null");
        notNull(endTime, "endTime can't be null");
        this.sectionId = sectionId;
        this.subjectId = subjectId;
        this.days = days;
        this.startTime = startTime;
        this.endTime = endTime;
    }

    public void checkSameSubject(EnrolledSection other) {
        if (this.subjectId.equals(other.subjectId)) {
            throw new SameSubjectException(
                    "Section " + this.sectionId + " & " + other.sectionId + " have same subject " + subjectId);
        }
    }

    public void checkPrereqs(){

    }

    public void checkForScheduleConflict(EnrolledSection other) {
        if (this.days.equals(other.days)
                && this.startTime.isBefore(other.endTime)
                && this.endTime.isAfter(other.startTime)) {
            throw new ScheduleConflictException(
                    "Schedule conflict between " + this.sectionId + " and " + other.sectionId);
        }
    }

    public String getSectionId() { return sectionId; }
    public String getSubjectId() { return subjectId; }
    public String getDays() { return days; }
    public LocalTime getStartTime() { return startTime; }
    public LocalTime getEndTime() { return endTime; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        EnrolledSection that = (EnrolledSection) o;
        return Objects.equals(sectionId, that.sectionId);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(sectionId);
    }

    protected EnrolledSection() {}
}