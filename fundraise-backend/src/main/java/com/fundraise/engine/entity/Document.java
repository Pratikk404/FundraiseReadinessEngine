package com.fundraise.engine.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "documents")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Document {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DocumentType type;

    private String filename;

    private String storageUrl;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private ProcessingStatus processingStatus = ProcessingStatus.PENDING;

    @CreationTimestamp
    private LocalDateTime uploadDate;

    public enum DocumentType {
        CAP_TABLE,
        INCORPORATION,
        BOARD_RESOLUTION,
        FINANCIAL_STATEMENT,
        SHA,
        /** Registered valuer's report supporting the issue price. */
        VALUATION_REPORT,
        /** DPIIT recognition certificate, needed as evidence of status on a given date. */
        DPIIT_CERTIFICATE,
        /** Return of allotment filed with the registrar. */
        PAS_3,
        /** Filing of a special resolution with the registrar. */
        MGT_14,
        /** FEMA filing with the RBI for shares issued to a non-resident. */
        FC_GPR,
        /** Register of employee stock options. */
        SH_6,
        /** ESOP scheme and the special resolution adopting it. */
        ESOP_SCHEME
    }

    public enum ProcessingStatus {
        PENDING, PROCESSING, COMPLETED, FAILED
    }
}
