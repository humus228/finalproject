package com.egeprep.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "assignment_submissions", uniqueConstraints = @UniqueConstraint(name = "uk_assignment_submission", columnNames = {"assignment_id", "user_id"}))
public class AssignmentSubmission {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assignment_id", nullable = false)
    private Assignment assignment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "correct_count", nullable = false)
    private int correctCount;

    @Column(name = "total_count", nullable = false)
    private int totalCount;

    @Column(name = "subtopic_results_json", columnDefinition = "TEXT")
    private String subtopicResultsJson;

    @Column(name = "taken_at", nullable = false)
    private Instant takenAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Assignment getAssignment() { return assignment; }
    public void setAssignment(Assignment assignment) { this.assignment = assignment; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public int getCorrectCount() { return correctCount; }
    public void setCorrectCount(int correctCount) { this.correctCount = correctCount; }
    public int getTotalCount() { return totalCount; }
    public void setTotalCount(int totalCount) { this.totalCount = totalCount; }
    public String getSubtopicResultsJson() { return subtopicResultsJson; }
    public void setSubtopicResultsJson(String subtopicResultsJson) { this.subtopicResultsJson = subtopicResultsJson; }
    public Instant getTakenAt() { return takenAt; }
    public void setTakenAt(Instant takenAt) { this.takenAt = takenAt; }
}
