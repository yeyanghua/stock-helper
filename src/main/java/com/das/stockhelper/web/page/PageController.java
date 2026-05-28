package com.das.stockhelper.web.page;

import com.das.stockhelper.entity.AnalysisResult;
import com.das.stockhelper.entity.StockBasic;
import com.das.stockhelper.entity.Watchlist;
import com.das.stockhelper.repository.StockBasicRepository;
import com.das.stockhelper.service.DataCollectionService;
import com.das.stockhelper.service.StockAnalysisService;
import com.das.stockhelper.service.WatchlistService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Controller
@RequiredArgsConstructor
public class PageController {

    private final WatchlistService watchlistService;
    private final StockAnalysisService analysisService;
    private final StockBasicRepository stockBasicRepository;
    private final DataCollectionService dataCollectionService;
    private final ObjectMapper objectMapper;

    @GetMapping("/")
    public String index(Model model) {
        List<Watchlist> watchlist = watchlistService.listAll();
        // 查询每只股票名称
        Map<String, String> stockNames = new java.util.HashMap<>();
        for (Watchlist item : watchlist) {
            stockBasicRepository.findByCode(item.getCode())
                    .ifPresent(stock -> stockNames.put(item.getCode(), stock.getName()));
        }
        model.addAttribute("watchlist", watchlist);
        model.addAttribute("stockNames", stockNames);
        return "index";
    }

    @GetMapping("/stock/{code}")
    public String stock(@PathVariable String code, Model model) {
        model.addAttribute("code", code);
        // 查询股票名称
        stockBasicRepository.findByCode(code).ifPresent(stock ->
                model.addAttribute("stockName", stock.getName())
        );
        analysisService.getLatestAnalysis(code).ifPresent(result -> {
            model.addAttribute("analysis", result);
            try {
                List<Map<String, Object>> allSignals = objectMapper.readValue(
                        result.getSignalsJson() == null ? "[]" : result.getSignalsJson(),
                        new TypeReference<List<Map<String, Object>>>() {});
                model.addAttribute("signals", allSignals);
            } catch (Exception e) {
                model.addAttribute("signals", List.of());
            }
        });
        return "stock";
    }

    @PostMapping("/watchlist/add")
    public String addWatchlist(@RequestParam String code) {
        watchlistService.addToWatchlist(code, "default");
        // 采集该股票的基本信息（股票名称等）
        dataCollectionService.collectStockData(code);
        return "redirect:/";
    }

    @PostMapping("/watchlist/remove")
    public String removeWatchlist(@RequestParam String code) {
        watchlistService.removeFromWatchlist(code, "default");
        return "redirect:/";
    }

    @PostMapping("/stock/{code}/analyze")
    public String analyzeStock(@PathVariable String code) {
        analysisService.analyzeStock(code);
        return "redirect:/stock/" + code;
    }
}
