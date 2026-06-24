package com.egeprep.web;

import com.egeprep.dto.CabinetDtos;
import com.egeprep.model.Subtopic;
import com.egeprep.model.TestResult;
import com.egeprep.model.User;
import com.egeprep.repo.SubtopicRepository;
import com.egeprep.repo.TestResultRepository;
import com.egeprep.repo.UserRepository;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.ResponseEntity;
import com.egeprep.security.AuthUserDetails;
import org.springframework.security.core.annotation.AuthenticationPrincipal;

import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/stats")
public class TestResultController {

    private final TestResultRepository testResultRepository;
    private final UserRepository userRepository;
    private final SubtopicRepository subtopicRepository;
    private final ObjectMapper objectMapper;

    public TestResultController(
            TestResultRepository testResultRepository,
            UserRepository userRepository,
            SubtopicRepository subtopicRepository,
            ObjectMapper objectMapper
    ) {
        this.testResultRepository = testResultRepository;
        this.userRepository = userRepository;
        this.subtopicRepository = subtopicRepository;
        this.objectMapper = objectMapper;
    }

    // ── DTO ───────────────────────────────────────────────────────────

    public record SaveRequest(
            int correctCount,
            int totalCount,
            List<Long> subtopicIds,
            List<CabinetDtos.SubtopicResultItem> subtopicResults
    ) {}

    public record ResultRow(
            Long id,
            int correctCount,
            int totalCount,
            int percent,
            String subtopicLabel,
            Instant takenAt
    ) {}

    // ── POST /api/stats/results  ──────────────────────────────────────

    /**
     * Called by the frontend right after the user submits a variant.
     */
    @PostMapping("/results")
    public ResponseEntity<ResultRow> save(
            @AuthenticationPrincipal AuthUserDetails principal,
            @RequestBody SaveRequest body
    ) {
        User user = userRepository.findById(principal.id())
                .orElseThrow(() -> new RuntimeException("User not found"));

        // Build a human-readable label from subtopic names
        String label = body.subtopicIds().stream()
                .map(id -> subtopicRepository.findById(id)
                        .map(Subtopic::getName)
                        .orElse("?"))
                .collect(Collectors.joining(", "));

        String idsStr = body.subtopicIds().stream()
                .map(String::valueOf)
                .collect(Collectors.joining(","));

        TestResult result = new TestResult();
        result.setUser(user);
        result.setCorrectCount(body.correctCount());
        result.setTotalCount(body.totalCount());
        result.setSubtopicIds(idsStr);
        result.setSubtopicLabel(label);
        if (body.subtopicResults() != null && !body.subtopicResults().isEmpty()) {
            try {
                result.setSubtopicResultsJson(objectMapper.writeValueAsString(body.subtopicResults()));
            } catch (Exception ignored) {
                // keep result without per-subtopic breakdown
            }
        }
        result.setTakenAt(Instant.now());

        TestResult saved = testResultRepository.save(result);
        return ResponseEntity.ok(toRow(saved));
    }

    // ── GET /api/stats/results  ───────────────────────────────────────

    /**
     * Returns all past results for the authenticated user, newest first.
     */
    @GetMapping("/results")
    public ResponseEntity<List<ResultRow>> list(
            @AuthenticationPrincipal AuthUserDetails principal
    ) {
        User user = userRepository.findById(principal.id())
                .orElseThrow(() -> new RuntimeException("User not found"));

        List<ResultRow> rows = testResultRepository
                .findByUserIdOrderByTakenAtDesc(user.getId())
                .stream()
                .map(this::toRow)
                .toList();

        return ResponseEntity.ok(rows);
    }

    // ── helpers ───────────────────────────────────────────────────────

    private ResultRow toRow(TestResult r) {
        int pct = r.getTotalCount() > 0
                ? Math.round(100f * r.getCorrectCount() / r.getTotalCount())
                : 0;
        return new ResultRow(
                r.getId(),
                r.getCorrectCount(),
                r.getTotalCount(),
                pct,
                r.getSubtopicLabel(),
                r.getTakenAt()
        );
    }
}
