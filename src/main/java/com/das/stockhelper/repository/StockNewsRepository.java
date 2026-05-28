package com.das.stockhelper.repository;

import com.das.stockhelper.entity.StockNews;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDateTime;
import java.util.List;

public interface StockNewsRepository extends JpaRepository<StockNews, Long> {
    List<StockNews> findByCodeAndPublishDateBetweenOrderByPublishDateDesc(String code, LocalDateTime start, LocalDateTime end);
    List<StockNews> findTop20ByCodeOrderByPublishDateDesc(String code);
}
