package com.fundraise.engine.service;

import com.fundraise.engine.dto.CompanyDetailDto;
import com.fundraise.engine.dto.CompanyDto;
import com.fundraise.engine.dto.CompanyRequest;
import com.fundraise.engine.dto.DocumentDto;
import com.fundraise.engine.entity.Company;
import com.fundraise.engine.entity.ReadinessScore;
import com.fundraise.engine.entity.User;
import com.fundraise.engine.repository.CompanyRepository;
import com.fundraise.engine.repository.FindingRepository;
import com.fundraise.engine.repository.ReadinessScoreRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CompanyService {

    private final CompanyRepository companyRepository;
    private final FindingRepository findingRepository;
    private final ReadinessScoreRepository readinessScoreRepository;

    public List<CompanyDto> getCompaniesByUser(User user) {
        return companyRepository.findByOwner(user).stream()
                .map(company -> {
                    int critical = (int) findingRepository.findByCompanyId(company.getId()).stream()
                            .filter(f -> f.getSeverity() == com.fundraise.engine.entity.Finding.Severity.CRITICAL && !f.isResolved())
                            .count();
                    int warning = (int) findingRepository.findByCompanyId(company.getId()).stream()
                            .filter(f -> f.getSeverity() == com.fundraise.engine.entity.Finding.Severity.WARNING && !f.isResolved())
                            .count();
                    List<ReadinessScore> scores = readinessScoreRepository
                            .findByCompanyIdOrderByComputedAtDesc(company.getId());
                    return CompanyDto.fromEntity(company, critical, warning,
                            scores.isEmpty() ? null : scores.get(0).getComputedAt());
                })
                .toList();
    }

    /**
     * Loads a company and enforces that the authenticated user owns it.
     * Admins may access any company.
     */
    @Transactional(readOnly = true)
    public Company requireAccess(UUID companyId, User user) {
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new IllegalArgumentException("Company not found: " + companyId));

        if (!isAdmin(user) && (company.getOwner() == null
                || !company.getOwner().getId().equals(user.getId()))) {
            throw new AccessDeniedException("You do not have access to this company");
        }

        return company;
    }

    @Transactional(readOnly = true)
    public CompanyDetailDto getCompanyDetail(UUID companyId, User user) {
        Company company = requireAccess(companyId, user);

        return CompanyDetailDto.builder()
                .id(company.getId())
                .name(company.getName())
                .incorporationDate(company.getIncorporationDate())
                .dpiitStatus(company.getDpiitStatus())
                .dpiitRecognitionDate(company.getDpiitRecognitionDate())
                .createdAt(company.getCreatedAt())
                .documents(company.getDocuments().stream()
                        .map(DocumentDto::fromEntity)
                        .toList())
                .build();
    }

    @Transactional(readOnly = true)
    public boolean hasDocuments(UUID companyId, User user) {
        return !requireAccess(companyId, user).getDocuments().isEmpty();
    }

    public Company createCompany(CompanyRequest request, User owner) {
        Company company = Company.builder()
                .name(request.getName())
                .incorporationDate(request.getIncorporationDate())
                .dpiitStatus(request.getDpiitStatus() != null
                        ? request.getDpiitStatus()
                        : Company.DpiitStatus.UNKNOWN)
                .dpiitRecognitionDate(request.getDpiitRecognitionDate())
                .owner(owner)
                .build();
        return companyRepository.save(company);
    }

    public Company createCompany(Company company, User owner) {
        company.setId(null);
        company.setOwner(owner);
        return companyRepository.save(company);
    }

    public Company updateCompany(UUID id, CompanyRequest updates, User user) {
        Company company = requireAccess(id, user);
        company.setName(updates.getName());
        company.setIncorporationDate(updates.getIncorporationDate());
        if (updates.getDpiitStatus() != null) {
            company.setDpiitStatus(updates.getDpiitStatus());
        }
        company.setDpiitRecognitionDate(updates.getDpiitRecognitionDate());
        return companyRepository.save(company);
    }

    private boolean isAdmin(User user) {
        return user != null && user.getRole() == User.Role.ADMIN;
    }
}
