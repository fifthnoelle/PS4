package com.suizo.ps4.catalognode.repositories;

import com.suizo.ps4.catalognode.domain.Section;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

public interface SectionRepository extends JpaRepository<Section, Long> {
    Optional<Section> findBySectionIdAndArchivedFalse(String sectionId);
    List<Section> findAllByArchivedFalse();
    List<Section> findByFacultyIdAndArchivedFalse(int facultyId);



    boolean existsByRoom_RoomIdAndArchivedFalse(String roomId);
    boolean existsBySubject_SubjectIdAndArchivedFalse(String subjectId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Transactional
    @Query("UPDATE Section s SET s.numberOfStudents = s.numberOfStudents + 1, s.version = s.version + 1 " +
            "WHERE s.sectionId = :sectionId AND s.archived = false " +
            "AND s.numberOfStudents < (SELECT r.capacity FROM Room r WHERE r.roomId = s.room.roomId)")
    int tryIncrementSeats(@Param("sectionId") String sectionId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Transactional
    @Query("UPDATE Section s SET s.numberOfStudents = s.numberOfStudents - 1, s.version = s.version + 1 " +
            "WHERE s.sectionId = :sectionId AND s.archived = false " +
            "AND s.numberOfStudents > 0")
    int decrementSeats(@Param("sectionId") String sectionId);

    Optional<Section> findBySectionId(String sectionId);
    boolean existsBySectionId(String sectionId);

}