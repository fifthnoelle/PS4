package com.suizo.ps4.enrollmentnode.repositories;

import com.suizo.ps4.enrollmentnode.domain.Admin;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AdminRepository extends JpaRepository<Admin, Integer> {
    Optional<Admin> findByAdminIdAndArchivedFalse(int adminId);
    List<Admin> findAllByArchivedFalse();
    long countByArchivedFalse();

    @Query(value = "SELECT * FROM admin WHERE admin_id = :adminId", nativeQuery = true)
    Optional<Admin> findRawByAdminId(@Param("adminId") int adminId);
}
