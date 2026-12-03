package com.suizo.ps4.enrollmentnode.repositories;

import com.suizo.ps4.enrollmentnode.domain.Student;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface StudentRepository extends JpaRepository<Student, Integer> {
    Optional<Student> findByStudentIdAndArchivedFalse(int studentId);
    List<Student> findAllByArchivedFalse();
    List<Student> findBySections_SectionIdAndArchivedFalse(String sectionId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Student s WHERE s.studentId = :studentId")
    Optional<Student> findByIdForUpdate(@Param("studentId") int studentId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Student s WHERE s.studentId = :studentId AND s.archived = false")
    Optional<Student> findByStudentIdAndArchivedFalseForUpdate(@Param("studentId") int studentId);

    @Query(value = "SELECT * FROM student WHERE student_id = :studentId", nativeQuery = true)
    Optional<Student> findRawByStudentId(@Param("studentId") int studentId);
}
