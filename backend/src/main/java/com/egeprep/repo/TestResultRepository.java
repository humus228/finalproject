package com.egeprep.repo;

import com.egeprep.model.TestResult;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TestResultRepository extends JpaRepository<TestResult, Long> {

    /**
     * All results for a given user, newest first.
     */
    List<TestResult> findByUserIdOrderByTakenAtDesc(Long userId);
}
