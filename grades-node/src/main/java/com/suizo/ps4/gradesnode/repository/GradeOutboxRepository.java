package com.suizo.ps4.gradesnode.repository;

import com.suizo.ps4.gradesnode.domain.GradeOutboxEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface GradeOutboxRepository extends JpaRepository<GradeOutboxEvent, Long> {
    List<GradeOutboxEvent> findTop50ByProcessedFalseOrderByCreatedAtAsc();
}