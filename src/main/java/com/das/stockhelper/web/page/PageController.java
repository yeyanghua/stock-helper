package com.das.stockhelper.web.page;

import com.das.stockhelper.entity.Watchlist;
import com.das.stockhelper.service.StockAnalysisService;
import com.das.stockhelper.service.WatchlistService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Controller
@RequiredArgsConstructor
public class PageController {

    private final WatchlistService watchlistService;
    private final StockAnalysisService analysisService;

    @GetMapping("/")
    public String index(Model model) {
        List<Watchlist> watchlist = watchlistService.listAll();
        model.addAttribute("watchlist", watchlist);
        return "index";
    }

    @GetMapping("/stock/{code}")
    public String stock(@PathVariable String code, Model model) {
        model.addAttribute("code", code);
        analysisService.getLatestAnalysis(code).ifPresent(result ->
                model.addAttribute("analysis", result)
        );
        return "stock";
    }

    @PostMapping("/watchlist/add")
    public String addWatchlist(@RequestParam String code) {
        watchlistService.addToWatchlist(code, "default");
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
