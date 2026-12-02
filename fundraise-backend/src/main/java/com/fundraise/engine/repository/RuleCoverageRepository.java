package com.fundraise.engine.repository;

import com.fundraise.engine.entity.RuleCoverage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface RuleCoverageRepository extends JpaRepository<RuleCoverage, Long> {

    List<RuleCoverage> findByCompanyIdOrderByIdAsc(UUID companyId);

    void deleteByCompanyId(UUID companyId);
}
