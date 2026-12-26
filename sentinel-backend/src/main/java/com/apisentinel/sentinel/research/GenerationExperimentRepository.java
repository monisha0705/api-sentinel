package com.apisentinel.sentinel.research;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface GenerationExperimentRepository extends JpaRepository<GenerationExperimentEntity, UUID> {
    List<GenerationExperimentEntity> findAllByOrderByCreatedAtDesc();
}
