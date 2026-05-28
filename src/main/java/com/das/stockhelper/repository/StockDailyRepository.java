package com.das.stockhelper.repository;

import com.das.stockhelper.entity.StockDaily;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;

public interface StockDailyRepository extends JpaRepository<StockDaily, Long> {
    List<StockDaily> findByCodeAndTradeDateBetweenOrderByTradeDateAsc(String code, LocalDate start, LocalDate end);
    List<StockDaily> findTop60ByCodeOrderByTradeDateDesc(String code);
}
