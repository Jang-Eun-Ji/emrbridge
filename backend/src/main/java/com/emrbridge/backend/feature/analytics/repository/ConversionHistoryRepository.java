package com.emrbridge.backend.feature.analytics.repository;

import com.emrbridge.backend.feature.analytics.domain.ConversionHistory;
import com.emrbridge.backend.feature.analytics.domain.ConversionStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ConversionHistoryRepository extends JpaRepository<ConversionHistory, Long> {

    Optional<ConversionHistory> findByCorrelationId(String correlationId);

    List<ConversionHistory> findTop50ByOrderByUpdatedAtDesc();

    long countByStatus(ConversionStatus status);
}
