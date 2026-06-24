package com.egeprep.repo;

import com.egeprep.model.Assignment;
import com.egeprep.model.AssignmentStatus;
import com.egeprep.model.TeacherGroup;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface TeacherGroupRepository extends JpaRepository<TeacherGroup, Long> {
    List<TeacherGroup> findByTeacherIdOrderByCreatedAtDesc(Long teacherId);

    Optional<TeacherGroup> findByIdAndTeacherId(Long id, Long teacherId);

    Optional<TeacherGroup> findByJoinCodeIgnoreCase(String joinCode);

    boolean existsByJoinCodeIgnoreCase(String joinCode);
}
