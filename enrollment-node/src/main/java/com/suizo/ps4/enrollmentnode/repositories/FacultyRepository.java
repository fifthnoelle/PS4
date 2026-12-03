package com.suizo.ps4.enrollmentnode.repositories;

import com.suizo.ps4.enrollmentnode.domain.Faculty;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface FacultyRepository extends JpaRepository<Faculty, Integer> {
    Optional<Faculty> findByFacultyIdAndArchivedFalse(Integer facultyId);
    List<Faculty> findAllByArchivedFalse();
    boolean existsByFacultyIdAndArchivedFalse(Integer facultyId);

    @Query(value = "SELECT * FROM faculty WHERE faculty_id = :facultyId", nativeQuery = true)
    Optional<Faculty> findRawByFacultyId(@Param("facultyId") int facultyId);
}

