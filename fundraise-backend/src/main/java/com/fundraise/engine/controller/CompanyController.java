package com.fundraise.engine.controller;

import com.fundraise.engine.dto.CompanyDetailDto;
import com.fundraise.engine.dto.CompanyDto;
import com.fundraise.engine.dto.CompanyRequest;
import com.fundraise.engine.entity.Company;
import com.fundraise.engine.entity.User;
import com.fundraise.engine.service.CompanyService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/companies")
@RequiredArgsConstructor
@Tag(name = "Companies", description = "Manage startups and their compliance profiles")
public class CompanyController {

    private final CompanyService companyService;

    @GetMapping
    @Operation(summary = "List my companies", description = "Get all companies owned by the authenticated user.")
    public ResponseEntity<List<CompanyDto>> getMyCompanies(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(companyService.getCompaniesByUser(user));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get company details", description = "Get full details of a specific company including documents.")
    public ResponseEntity<CompanyDetailDto> getCompany(
            @PathVariable UUID id,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(companyService.getCompanyDetail(id, user));
    }

    @PostMapping
    @Operation(summary = "Create company", description = "Register a new startup company profile.")
    public ResponseEntity<CompanyDetailDto> createCompany(
            @Valid @RequestBody CompanyRequest request,
            @AuthenticationPrincipal User user) {
        Company company = companyService.createCompany(request, user);
        return ResponseEntity.ok(companyService.getCompanyDetail(company.getId(), user));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update company", description = "Update company details (name, DPIIT status, etc).")
    public ResponseEntity<CompanyDetailDto> updateCompany(
            @PathVariable UUID id,
            @Valid @RequestBody CompanyRequest request,
            @AuthenticationPrincipal User user) {
        companyService.updateCompany(id, request, user);
        return ResponseEntity.ok(companyService.getCompanyDetail(id, user));
    }

    @GetMapping("/{id}/status")
    @Operation(summary = "Company status summary", description = "Quick status overview: DPIIT status, document count, etc.")
    public ResponseEntity<Map<String, Object>> getCompanyStatus(
            @PathVariable UUID id,
            @AuthenticationPrincipal User user) {
        Company company = companyService.requireAccess(id, user);
        return ResponseEntity.ok(Map.of(
                "id", company.getId(),
                "name", company.getName(),
                "dpiitStatus", company.getDpiitStatus(),
                "hasIncorporationDocs", companyService.hasDocuments(id, user)
        ));
    }
}
