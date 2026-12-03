package com.suizo.ps4.catalognode.repositories;

import com.suizo.ps4.catalognode.domain.Subject;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SubjectRepository extends JpaRepository<Subject, Long> {
    Optional<Subject> findBySubjectIdAndArchivedFalse(String subjectId);
    List<Subject> findAllByArchivedFalse();

    Optional<Subject> findBySubjectId(String subjectId);
    boolean existsBySubjectId(String subjectId);

    boolean existsByPrerequisites_SubjectIdAndArchivedFalse(String subjectId);

}
