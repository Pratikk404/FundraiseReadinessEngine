package com.fundraise.engine.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * The outcome of one rule for the latest compliance run, kept so a report can state what was checked
 * and what could not be checked. Findings record problems; this records coverage.
 */
@Entity
@Table(name = "rule_coverage")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RuleCoverage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @Column(nullable = false)
    private String ruleId;

    @Column(nullable = false)
    private String category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status;

    /** Why the rule could not check everything it needed. Null when the rule had what it needed. */
    @Column(columnDefinition = "TEXT")
    private String reason;

    @CreationTimestamp
    private LocalDateTime computedAt;

    public enum Status {
        PASS, FAIL, INSUFFICIENT_EVIDENCE
    }
}
