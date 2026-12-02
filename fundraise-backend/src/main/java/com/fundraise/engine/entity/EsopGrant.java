package com.fundraise.engine.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "esop_grants")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EsopGrant {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    private String grantee;

    @Column(nullable = false)
    private Long shares;

    @Builder.Default
    private Boolean boardApproved = false;

    private LocalDate grantDate;

    /** Date the options vest. Null when the vesting schedule was not provided. */
    private LocalDate vestingDate;

    /**
     * Whether the grantee is a promoter, part of the promoter group, or a director holding more than 10%
     * of equity. Rule 12 excludes them from "employee" unless the company is a recognised startup inside
     * its ten-year window. Null means the grantee's status was not recorded.
     */
    private Boolean promoterOrMajorHolder;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "source_document_id")
    private Document sourceDocument;

    @CreationTimestamp
    private LocalDateTime createdAt;
}
