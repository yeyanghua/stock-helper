package com.das.stockhelper.repository;

import com.das.stockhelper.entity.StockBasic;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface StockBasicRepository extends JpaRepository<StockBasic, Long> {
    Optional<StockBasic> findByCode(String code);
    List<StockBasic> findByNameContaining(String keyword);
    List<StockBasic> findByIndustry(String industry);
}
