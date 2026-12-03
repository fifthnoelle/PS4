package com.suizo.ps4.authnode.repository;

import com.suizo.ps4.authnode.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByUsername(String username);
    boolean existsByUsername(String username);
    boolean existsByRoleAndReferenceId(Role role, Integer referenceId);
}