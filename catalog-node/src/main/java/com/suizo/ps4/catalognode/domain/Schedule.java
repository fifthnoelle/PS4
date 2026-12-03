package com.suizo.ps4.catalognode.domain;

import jakarta.persistence.*;

import java.util.Objects;

import static org.apache.commons.lang3.Validate.notNull;

@Embeddable
public class Schedule {

    @Enumerated(EnumType.STRING)
    private Days days;

    @Embedded
    private Period period;

    public Schedule(Days days, Period period) {
        notNull(days, "days can't be null");
        notNull(period, "period can't be null");
        this.days = days;
        this.period = period;
    }

    public void checkOverlap(Schedule other) {
        if (this.days.equals(other.days)) {
            this.period.checkOverlap(other.period);
        }
    }

    public Days getDays() {
        return days;
    }
    public Period getPeriod() {
        return period;
    }

    @Override
    public String toString() {
        return days + " " + period;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;

        Schedule schedule = (Schedule) o;

        if (days != schedule.days) return false;
        return period == schedule.period;
    }

    @Override
    public int hashCode() {
        return Objects.hash(days, period);
    }

    // For JPA only! Do not call!
    protected Schedule() {}
}



