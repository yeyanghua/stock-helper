package com.das.stockhelper.web.api;

import com.das.stockhelper.entity.AnalysisResult;
import com.das.stockhelper.service.StockAnalysisService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Optional;

@RestController
@RequestMapping("/api/stock")
@RequiredArgsConstructor
public class StockApiController {

    private final StockAnalysisService analysisService;

    @PostMapping("/{code}/analyze")
    public ApiResponse<AnalysisResult> analyze(@PathVariable String code) {
        return ApiResponse.ok(analysisService.analyzeStock(code));
    }

    @GetMapping("/{code}/analysis")
    public ApiResponse<AnalysisResult> getAnalysis(@PathVariable String code) {
        Optional<AnalysisResult> result = analysisService.getLatestAnalysis(code);
        return ApiResponse.ok(result.orElse(null));
    }

    @GetMapping("/{code}/score")
    public ApiResponse<AnalysisResult> getScore(@PathVariable String code) {
        Optional<AnalysisResult> result = analysisService.getLatestAnalysis(code);
        return ApiResponse.ok(result.orElse(null));
    }
}
