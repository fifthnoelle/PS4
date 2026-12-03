package com.suizo.ps4.catalognode.repositories;

import com.suizo.ps4.catalognode.domain.SeatReservation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SeatReservationRepository extends JpaRepository<SeatReservation, Long> {

    boolean existsBySectionIdAndStudentId(String sectionId, int studentId);

    @Modifying
    @Query("DELETE FROM SeatReservation r WHERE r.sectionId = :sectionId AND r.studentId = :studentId")
    int deleteBySectionIdAndStudentId(@Param("sectionId") String sectionId, @Param("studentId") int studentId);
}