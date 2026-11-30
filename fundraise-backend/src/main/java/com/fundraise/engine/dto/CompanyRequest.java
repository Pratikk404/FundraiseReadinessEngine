package com.fundraise.engine.dto;

import com.fundraise.engine.entity.Company;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.time.LocalDate;

@Data
public class CompanyRequest {
    @NotBlank(message = "Company name is required")
    private String name;
    private LocalDate incorporationDate;
    private Company.DpiitStatus dpiitStatus;
    private LocalDate dpiitRecognitionDate;
}
