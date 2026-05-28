package com.das.stockhelper.web.api;

import com.das.stockhelper.entity.Watchlist;
import com.das.stockhelper.service.WatchlistService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/watchlist")
@RequiredArgsConstructor
public class WatchlistApiController {

    private final WatchlistService watchlistService;

    @GetMapping
    public ApiResponse<List<Watchlist>> list() {
        return ApiResponse.ok(watchlistService.listAll());
    }

    @PostMapping
    public ApiResponse<Watchlist> add(@RequestBody Map<String, String> body) {
        String code = body.get("code");
        String group = body.getOrDefault("group", "default");
        return ApiResponse.ok(watchlistService.addToWatchlist(code, group));
    }

    @DeleteMapping("/{code}")
    public ApiResponse<Void> remove(@PathVariable String code,
                                     @RequestParam(defaultValue = "default") String group) {
        watchlistService.removeFromWatchlist(code, group);
        return ApiResponse.ok(null);
    }
}
