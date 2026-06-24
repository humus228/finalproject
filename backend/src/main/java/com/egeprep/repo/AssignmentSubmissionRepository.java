package com.egeprep.repo;

import com.egeprep.model.AssignmentSubmission;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AssignmentSubmissionRepository extends JpaRepository<AssignmentSubmission, Long> {
    Optional<AssignmentSubmission> findByAssignmentIdAndUserId(Long assignmentId, Long userId);

    List<AssignmentSubmission> findByAssignmentIdOrderByTakenAtDesc(Long assignmentId);

    @Query("SELECT s FROM AssignmentSubmission s JOIN FETCH s.user WHERE s.assignment.id = :assignmentId")
    List<AssignmentSubmission> findByAssignmentIdWithUsers(@Param("assignmentId") Long assignmentId);

    long countByAssignmentId(Long assignmentId);

    @Query("""
            SELECT s FROM AssignmentSubmission s
            JOIN FETCH s.user
            JOIN FETCH s.assignment a
            WHERE a.group.id = :groupId
            ORDER BY s.takenAt DESC
            """)
    List<AssignmentSubmission> findByGroupIdWithUsers(@Param("groupId") Long groupId);

    Optional<AssignmentSubmission> findFirstByUserIdOrderByTakenAtDesc(Long userId);
}
