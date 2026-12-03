package com.suizo.ps4.gradesnode.repository;

import com.suizo.ps4.gradesnode.domain.Grade;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface GradeRepository extends JpaRepository<Grade, Long> {
    List<Grade> findByStudentId(Integer studentId);
    List<Grade> findBySectionId(String sectionId);
    List<Grade> findByFacultyId(Integer facultyId);
    Optional<Grade> findByStudentIdAndSectionId(Integer studentId, String sectionId);
}