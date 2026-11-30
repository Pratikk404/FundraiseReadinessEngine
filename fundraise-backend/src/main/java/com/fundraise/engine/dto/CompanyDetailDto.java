package com.fundraise.engine.dto;

import com.fundraise.engine.entity.Company;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Data
@AllArgsConstructor
@Builder
public class CompanyDetailDto {
    private UUID id;
    private String name;
    private LocalDate incorporationDate;
    private Company.DpiitStatus dpiitStatus;
    private LocalDate dpiitRecognitionDate;
    private LocalDateTime createdAt;
    private List<DocumentDto> documents;
}
