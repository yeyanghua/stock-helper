package com.das.stockhelper.repository;

import com.das.stockhelper.entity.StockFinancial;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface StockFinancialRepository extends JpaRepository<StockFinancial, Long> {
    Optional<StockFinancial> findTopByCodeOrderByReportDateDesc(String code);
    List<StockFinancial> findByCodeAndReportDateBetweenOrderByReportDateDesc(String code, LocalDate start, LocalDate end);
}
