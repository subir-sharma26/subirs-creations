package com.teslafin.repository;

import com.teslafin.domain.FilingMetadata;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface FilingMetadataRepository extends JpaRepository<FilingMetadata, Long> {
    Optional<FilingMetadata> findByAccessionNumber(String accessionNumber);
}
