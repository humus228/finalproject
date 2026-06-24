package com.egeprep.repo;

import com.egeprep.model.Assignment;
import com.egeprep.model.AssignmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AssignmentRepository extends JpaRepository<Assignment, Long> {
    List<Assignment> findByTeacherIdOrderByCreatedAtDesc(Long teacherId);

    List<Assignment> findByGroupIdOrderByCreatedAtDesc(Long groupId);

    List<Assignment> findByTeacherIdAndStatusOrderByCreatedAtDesc(Long teacherId, AssignmentStatus status);

    Optional<Assignment> findByIdAndTeacherId(Long id, Long teacherId);

    @Query("""
            SELECT a FROM Assignment a
            JOIN FETCH a.group g
            JOIN GroupMember gm ON gm.group = g
            WHERE gm.user.id = :userId
            ORDER BY a.createdAt DESC
            """)
    List<Assignment> findAllForStudent(@Param("userId") Long userId);

    @Query("""
            SELECT a FROM Assignment a
            JOIN FETCH a.group g
            JOIN GroupMember gm ON gm.group = g
            WHERE gm.user.id = :userId AND a.status = :status
            ORDER BY a.createdAt DESC
            """)
    List<Assignment> findActiveForStudent(@Param("userId") Long userId, @Param("status") AssignmentStatus status);

    long countByGroupIdAndStatus(Long groupId, AssignmentStatus status);
}
