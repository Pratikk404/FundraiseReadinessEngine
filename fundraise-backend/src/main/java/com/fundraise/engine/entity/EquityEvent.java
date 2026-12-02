package com.fundraise.engine.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "equity_events")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EquityEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    private String roundName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private InstrumentType instrumentType;

    @Column(nullable = false)
    private Long sharesIssued;

    private BigDecimal pricePerShare;

    /**
     * The allotment/issue date for an issuance event. This is the statutory date the PAS-3, MGT-14 and
     * FC-GPR deadlines run from.
     */
    @Column(nullable = false)
    private LocalDate eventDate;

    // ---------------------------------------------------------------------------------------------
    // Provenance chain: authority, money, allotment, record.
    // Every field is optional because a missing date means the evidence was not provided, not that the
    // step never happened. A rule reports the absence as insufficient evidence rather than a breach.
    // ---------------------------------------------------------------------------------------------

    /** Board resolution authorising the allotment. */
    private LocalDate boardResolutionDate;

    /** Shareholder special resolution, needed for private placements and ESOP schemes. */
    private LocalDate specialResolutionDate;

    /** Date the consideration was received. Private placement allotment must follow receipt of funds. */
    private LocalDate fundsReceivedDate;

    /** Date the return of allotment (PAS-3) was filed with the registrar. */
    private LocalDate pas3FiledDate;

    /** Date the special resolution (MGT-14) was filed with the registrar. */
    private LocalDate mgt14FiledDate;

    /** Date the allottee was entered in the register of members or the certificate was issued. */
    private LocalDate registerEntryDate;

    /** Date the FC-GPR was filed with the RBI. Only relevant where the allottee is non-resident. */
    private LocalDate fcgprFiledDate;

    /**
     * Whether the allottee is a non-resident. Null means residency was never recorded, which is not the
     * same as domestic and must not be treated as a pass by the FEMA checks.
     */
    private Boolean nonResidentInvestor;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "source_document_id")
    private Document sourceDocument;

    @CreationTimestamp
    private LocalDateTime createdAt;

    public enum InstrumentType {
        COMMON, PREFERRED_A, PREFERRED_B, ESOP_POOL, CONVERTIBLE_NOTE, SAFE
    }
}
