package com.emrbridge.backend.feature.analytics.domain;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "pipeline_stage")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PipelineStage {

    @Id
    @Column(name = "stage_key", length = 32)
    private String stageKey;

    @Column(nullable = false, length = 20)
    @Builder.Default
    private String status = "idle";

    @Column(name = "record_count")
    private Long recordCount;

    @Column(name = "last_run_at")
    private LocalDateTime lastRunAt;

    @Column(length = 500)
    private String message;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    @PreUpdate
    public void touch() {
        updatedAt = LocalDateTime.now();
    }
}
