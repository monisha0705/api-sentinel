package com.apisentinel.sentinel.repository;

import com.apisentinel.sentinel.testgeneration.TestExecutionEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface TestExecutionRepository extends JpaRepository<TestExecutionEntity, Long> {
    List<TestExecutionEntity> findTop200ByOrderByExecutedAtDesc();
    List<TestExecutionEntity> findByRunIdOrderByExecutedAtAsc(UUID runId);
}
