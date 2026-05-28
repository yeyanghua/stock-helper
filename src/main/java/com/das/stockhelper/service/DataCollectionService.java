package com.das.stockhelper.service;

import com.das.stockhelper.entity.StockBasic;
import com.das.stockhelper.entity.StockDaily;
import com.das.stockhelper.entity.StockFinancial;
import com.das.stockhelper.entity.StockFundFlow;
import com.das.stockhelper.entity.StockNews;
import com.das.stockhelper.repository.StockBasicRepository;
import com.das.stockhelper.repository.StockDailyRepository;
import com.das.stockhelper.repository.StockFinancialRepository;
import com.das.stockhelper.repository.StockFundFlowRepository;
import com.das.stockhelper.repository.StockNewsRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Random;

@Slf4j
@Service
@RequiredArgsConstructor
public class DataCollectionService {

    private final StockBasicRepository stockBasicRepository;
    private final StockDailyRepository stockDailyRepository;
    private final StockFinancialRepository stockFinancialRepository;
    private final StockFundFlowRepository stockFundFlowRepository;
    private final StockNewsRepository stockNewsRepository;

    /**
     * 采集并保存股票数据
     * TODO: 这里应该调用 mootdx 实时行情接口获取真实数据
     * 目前用模拟数据演示，后续替换为真实数据源
     */
    @Transactional
    public void collectStockData(String stockCode) {
        log.info("开始采集股票数据: {}", stockCode);
        collectBasicInfo(stockCode);
        collectDailyData(stockCode);
        collectFinancialData(stockCode);
        collectFundFlowData(stockCode);
        collectNewsData(stockCode);
        log.info("股票数据采集完成: {}", stockCode);
    }

    private void collectBasicInfo(String stockCode) {
        if (stockBasicRepository.findByCode(stockCode).isPresent()) {
            log.debug("股票基本信息已存在: {}", stockCode);
            return;
        }
        StockBasic basic = StockBasic.builder()
                .code(stockCode)
                .name(getStockName(stockCode))
                .industry("未知")
                .listDate(LocalDate.of(2020, 1, 1))
                .build();
        stockBasicRepository.save(basic);
        log.info("保存股票基本信息: {} - {}", stockCode, basic.getName());
    }

    private void collectDailyData(String stockCode) {
        // 模拟生成60天交易日数据
        Random random = new Random(stockCode.hashCode());
        LocalDate today = LocalDate.now();
        double basePrice = 10 + random.nextDouble() * 90;

        for (int i = 59; i >= 0; i--) {
            LocalDate tradeDate = today.minusDays(i);
            if (tradeDate.getDayOfWeek().getValue() > 5) continue;

            double change = (random.nextDouble() - 0.5) * 2;
            double closePrice = basePrice * (1 + change * 0.02);
            double openPrice = closePrice * (1 + (random.nextDouble() - 0.5) * 0.01);
            double highPrice = Math.max(closePrice, openPrice) * (1 + random.nextDouble() * 0.02);
            double lowPrice = Math.min(closePrice, openPrice) * (1 - random.nextDouble() * 0.02);
            long volume = (long) (1000000 + random.nextDouble() * 9000000);

            StockDaily daily = StockDaily.builder()
                    .code(stockCode)
                    .tradeDate(tradeDate)
                    .openPrice(BigDecimal.valueOf(openPrice))
                    .closePrice(BigDecimal.valueOf(closePrice))
                    .highPrice(BigDecimal.valueOf(highPrice))
                    .lowPrice(BigDecimal.valueOf(lowPrice))
                    .volume(volume)
                    .amount(BigDecimal.valueOf(closePrice * volume))
                    .turnover(BigDecimal.valueOf(random.nextDouble() * 5))
                    .build();
            stockDailyRepository.save(daily);
            basePrice = closePrice;
        }
        log.info("保存60天行情数据: {}", stockCode);
    }

    private void collectFinancialData(String stockCode) {
        Random random = new Random(stockCode.hashCode());
        StockFinancial financial = StockFinancial.builder()
                .code(stockCode)
                .reportDate(LocalDate.now().minusMonths(3))
                .pe(BigDecimal.valueOf(10 + random.nextDouble() * 40))
                .pb(BigDecimal.valueOf(1 + random.nextDouble() * 5))
                .roe(BigDecimal.valueOf(0.05 + random.nextDouble() * 0.25))
                .revenueGrowth(BigDecimal.valueOf(-0.1 + random.nextDouble() * 0.5))
                .netProfitGrowth(BigDecimal.valueOf(-0.1 + random.nextDouble() * 0.5))
                .debtRatio(BigDecimal.valueOf(0.3 + random.nextDouble() * 0.5))
                .dividendYield(BigDecimal.valueOf(random.nextDouble() * 0.05))
                .build();
        stockFinancialRepository.save(financial);
        log.info("保存财务数据: {}", stockCode);
    }

    private void collectFundFlowData(String stockCode) {
        Random random = new Random(stockCode.hashCode());
        LocalDate today = LocalDate.now();
        for (int i = 0; i < 5; i++) {
            LocalDate tradeDate = today.minusDays(i);
            if (tradeDate.getDayOfWeek().getValue() > 5) continue;

            StockFundFlow fundFlow = StockFundFlow.builder()
                    .code(stockCode)
                    .tradeDate(tradeDate)
                    .northFlow(BigDecimal.valueOf((random.nextDouble() - 0.4) * 10000000))
                    .marginBalance(BigDecimal.valueOf(random.nextDouble() * 100000000))
                    .dragonTiger("游资净买入")
                    .blockTrade("正常")
                    .unlockSchedule("无解禁")
                    .build();
            stockFundFlowRepository.save(fundFlow);
        }
        log.info("保存资金流数据: {}", stockCode);
    }

    private void collectNewsData(String stockCode) {
        Random random = new Random(stockCode.hashCode());
        String[] titles = {"业绩预增", "新产品发布", "行业政策利好", "股权激励", "回购股份"};
        for (int i = 0; i < 10; i++) {
            StockNews news = StockNews.builder()
                    .code(stockCode)
                    .title(titles[random.nextInt(titles.length)] + " - " + stockCode)
                    .publishDate(LocalDate.now().minusDays(i).atStartOfDay())
                    .sentimentScore(BigDecimal.valueOf((random.nextDouble() - 0.3) * 2))
                    .source("模拟数据")
                    .build();
            stockNewsRepository.save(news);
        }
        log.info("保存新闻数据: {}条", 10);
    }

    private String getStockName(String code) {
        return "股票" + code;
    }
}