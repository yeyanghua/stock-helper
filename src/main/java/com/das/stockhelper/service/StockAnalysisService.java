package com.das.stockhelper.service;

import com.das.stockhelper.analysis.engine.AnalysisEngine;
import com.das.stockhelper.analysis.model.AnalysisResultVO;
import com.das.stockhelper.analysis.model.MarketData;
import com.das.stockhelper.datasource.plugin.MootdxQuoteSource;
import com.das.stockhelper.entity.AnalysisResult;
import com.das.stockhelper.repository.AnalysisResultRepository;
import com.das.stockhelper.llm.client.LlmClient;
import com.das.stockhelper.llm.prompt.PromptManager;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class StockAnalysisService {

    private final AnalysisEngine analysisEngine;
    private final MootdxQuoteSource quoteSource;
    private final AnalysisResultRepository resultRepository;
    private final LlmClient llmClient;
    private final PromptManager promptManager;
    private final ObjectMapper objectMapper;
    private final DataCollectionService dataCollectionService;

    @Transactional
    public AnalysisResult analyzeStock(String stockCode) {
        // 先采集数据（如果没有的话），TODO 后续替换为真实 mootdx 数据源
        dataCollectionService.collectStockData(stockCode);

        MarketData marketData = quoteSource.fetch(stockCode);
        List<AnalysisResultVO> results = analysisEngine.analyze(stockCode, marketData);
        int totalScore = analysisEngine.calculateTotalScore(stockCode, marketData);
        String operationAdvice = analysisEngine.getOperationAdvice(totalScore);

        Map<String, AnalysisResultVO> byDimension = results.stream()
                .collect(Collectors.toMap(AnalysisResultVO::getDimension, r -> r));

        int fundamentalScore = byDimension.getOrDefault("FUNDAMENTAL", AnalysisResultVO.builder().score(0).build()).getScore();
        int technicalScore = byDimension.getOrDefault("TECHNICAL", AnalysisResultVO.builder().score(0).build()).getScore();
        int newsFundScore = byDimension.getOrDefault("NEWS_FUND", AnalysisResultVO.builder().score(0).build()).getScore();

        String llmReport = generateLlmReport(stockCode, marketData, results, totalScore, operationAdvice);
        String signalsJson = generateSignalsJson(results);

        AnalysisResult entity = AnalysisResult.builder()
                .code(stockCode)
                .analysisDate(LocalDate.now())
                .totalScore(totalScore)
                .operationAdvice(operationAdvice)
                .fundamentalScore(fundamentalScore)
                .technicalScore(technicalScore)
                .newsFundScore(newsFundScore)
                .signalsJson(signalsJson)
                .llmReport(llmReport)
                .build();

        return resultRepository.save(entity);
    }

    public Optional<AnalysisResult> getLatestAnalysis(String stockCode) {
        return resultRepository.findTopByCodeOrderByAnalysisDateDesc(stockCode);
    }

    private String generateLlmReport(String stockCode, MarketData data,
                                      List<AnalysisResultVO> results,
                                      int totalScore, String advice) {
        try {
            Map<String, AnalysisResultVO> byDimension = results.stream()
                    .collect(Collectors.toMap(AnalysisResultVO::getDimension, r -> r));

            var fundamental = byDimension.getOrDefault("FUNDAMENTAL", AnalysisResultVO.builder().build());
            var technical = byDimension.getOrDefault("TECHNICAL", AnalysisResultVO.builder().build());
            var newsFund = byDimension.getOrDefault("NEWS_FUND", AnalysisResultVO.builder().build());

            String signalsText = results.stream()
                    .flatMap(r -> r.getSignals().stream())
                    .map(s -> "- [" + s.getType() + "] " + s.getDescription())
                    .collect(Collectors.joining("\n"));

            String template = """
                你是一个专业的A股投资分析师。请根据以下多维度分析数据，生成一份通俗易懂的综合分析报告。

                股票：{stockCode}({stockName})
                基本面评分：{fundamentalScore}/100
                技术面评分：{technicalScore}/100
                消息面/资金面评分：{newsFundScore}/100
                综合评分：{totalScore}/100
                操作建议：{operationAdvice}

                关键信号：
                {signals}

                请生成300字以内的综合分析报告。
                """;

            String prompt = promptManager.renderTemplate(template, Map.ofEntries(
                    Map.entry("stockCode", stockCode),
                    Map.entry("stockName", data.getStockName() != null ? data.getStockName() : ""),
                    Map.entry("fundamentalScore", String.valueOf(fundamental.getScore())),
                    Map.entry("fundamentalSummary", fundamental.getSummary() != null ? fundamental.getSummary() : ""),
                    Map.entry("technicalScore", String.valueOf(technical.getScore())),
                    Map.entry("technicalSummary", technical.getSummary() != null ? technical.getSummary() : ""),
                    Map.entry("newsFundScore", String.valueOf(newsFund.getScore())),
                    Map.entry("newsFundSummary", newsFund.getSummary() != null ? newsFund.getSummary() : ""),
                    Map.entry("totalScore", String.valueOf(totalScore)),
                    Map.entry("operationAdvice", advice),
                    Map.entry("signals", signalsText)
            ));

            return llmClient.chat(prompt);
        } catch (Exception e) {
            log.error("生成LLM报告失败", e);
            return "综合评分" + totalScore + "分，操作建议：" + advice;
        }
    }

    private String generateSignalsJson(List<AnalysisResultVO> results) {
        try {
            var allSignals = results.stream()
                    .flatMap(r -> r.getSignals().stream())
                    .toList();
            return objectMapper.writeValueAsString(allSignals);
        } catch (Exception e) {
            return "[]";
        }
    }
}
