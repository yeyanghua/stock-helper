package com.das.stockhelper.repository;

import com.das.stockhelper.entity.AnalysisResult;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface AnalysisResultRepository extends JpaRepository<AnalysisResult, Long> {
    Optional<AnalysisResult> findTopByCodeOrderByAnalysisDateDesc(String code);
    List<AnalysisResult> findByCodeAndAnalysisDateBetweenOrderByAnalysisDateDesc(String code, LocalDate start, LocalDate end);
}
