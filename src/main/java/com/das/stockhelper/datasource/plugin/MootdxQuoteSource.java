package com.das.stockhelper.datasource.plugin;

import com.das.stockhelper.analysis.model.MarketData;
import com.das.stockhelper.analysis.plugin.DataSourcePlugin;
import com.das.stockhelper.repository.StockBasicRepository;
import com.das.stockhelper.repository.StockDailyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class MootdxQuoteSource implements DataSourcePlugin {

    private final StockBasicRepository stockBasicRepository;
    private final StockDailyRepository stockDailyRepository;

    @Override
    public String name() {
        return "mootdx行情";
    }

    @Override
    public String dataType() {
        return "QUOTE";
    }

    @Override
    public MarketData fetch(String stockCode) {
        try {
            Map<String, Object> quoteData = new HashMap<>();
            Map<String, Object> techData = new HashMap<>();

            List<com.das.stockhelper.entity.StockDaily> dailyList = stockDailyRepository
                    .findTop60ByCodeOrderByTradeDateDesc(stockCode);

            if (!dailyList.isEmpty()) {
                var latest = dailyList.get(0);
                quoteData.put("currentPrice", latest.getClosePrice());
                quoteData.put("openPrice", latest.getOpenPrice());
                quoteData.put("highPrice", latest.getHighPrice());
                quoteData.put("lowPrice", latest.getLowPrice());
                quoteData.put("volume", latest.getVolume());
                quoteData.put("amount", latest.getAmount());
                techData.put("dailyList", dailyList);
            }

            stockBasicRepository.findByCode(stockCode)
                    .ifPresent(stock -> {
                        quoteData.put("name", stock.getName());
                        quoteData.put("industry", stock.getIndustry());
                    });

            return MarketData.builder()
                    .stockCode(stockCode)
                    .quoteData(quoteData)
                    .technicalData(List.of(techData))
                    .build();

        } catch (Exception e) {
            log.error("获取行情数据失败, stockCode={}", stockCode, e);
            return MarketData.builder().stockCode(stockCode).build();
        }
    }
}
