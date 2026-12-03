package com.suizo.ps4.enrollmentnode.repositories;

import com.suizo.ps4.enrollmentnode.domain.SeatOutboxEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SeatOutboxRepository extends JpaRepository<SeatOutboxEvent, Long> {
    List<SeatOutboxEvent> findTop50ByProcessedFalseOrderByCreatedAtAsc();
    List<SeatOutboxEvent> findByStudentIdAndSectionIdAndProcessedFalseOrderByCreatedAtAsc(int studentId, String sectionId);
}