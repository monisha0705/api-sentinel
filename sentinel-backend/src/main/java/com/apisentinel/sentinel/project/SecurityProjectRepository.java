package com.apisentinel.sentinel.project;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface SecurityProjectRepository extends JpaRepository<SecurityProjectEntity, UUID> {
    List<SecurityProjectEntity> findAllByOrderByUpdatedAtDesc();
}
