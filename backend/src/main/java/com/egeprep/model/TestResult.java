package com.egeprep.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "test_results")
public class TestResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "correct_count", nullable = false)
    private int correctCount;

    @Column(name = "total_count", nullable = false)
    private int totalCount;

    /**
     * Comma-separated subtopic IDs used in the variant, e.g. "3,7,12"
     */
    @Column(name = "subtopic_ids", nullable = false)
    private String subtopicIds;

    /**
     * Human-readable label built from subtopic names, e.g. "Алгебра, Тригонометрия"
     */
    @Column(name = "subtopic_label", columnDefinition = "TEXT")
    private String subtopicLabel;

    @Column(name = "subtopic_results_json", columnDefinition = "TEXT")
    private String subtopicResultsJson;

    @Column(name = "taken_at", nullable = false)
    private Instant takenAt = Instant.now();

    // ── getters / setters ──────────────────────────────────────────────

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }

    public int getCorrectCount() { return correctCount; }
    public void setCorrectCount(int correctCount) { this.correctCount = correctCount; }

    public int getTotalCount() { return totalCount; }
    public void setTotalCount(int totalCount) { this.totalCount = totalCount; }

    public String getSubtopicIds() { return subtopicIds; }
    public void setSubtopicIds(String subtopicIds) { this.subtopicIds = subtopicIds; }

    public String getSubtopicLabel() { return subtopicLabel; }
    public void setSubtopicLabel(String subtopicLabel) { this.subtopicLabel = subtopicLabel; }

    public String getSubtopicResultsJson() { return subtopicResultsJson; }
    public void setSubtopicResultsJson(String subtopicResultsJson) { this.subtopicResultsJson = subtopicResultsJson; }

    public Instant getTakenAt() { return takenAt; }
    public void setTakenAt(Instant takenAt) { this.takenAt = takenAt; }
}
