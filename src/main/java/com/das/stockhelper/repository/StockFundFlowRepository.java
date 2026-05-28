package com.das.stockhelper.repository;

import com.das.stockhelper.entity.StockFundFlow;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface StockFundFlowRepository extends JpaRepository<StockFundFlow, Long> {
    Optional<StockFundFlow> findTopByCodeOrderByTradeDateDesc(String code);
    List<StockFundFlow> findByCodeAndTradeDateBetweenOrderByTradeDateDesc(String code, LocalDate start, LocalDate end);
}
