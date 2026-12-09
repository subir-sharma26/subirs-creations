package com.teslafin.repository;

import com.teslafin.domain.IngestionAudit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface IngestionAuditRepository extends JpaRepository<IngestionAudit, Long> {
    Optional<IngestionAudit> findTopByOrderByStartedAtDesc();
}
