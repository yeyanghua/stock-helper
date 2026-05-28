package com.das.stockhelper.service;

import com.das.stockhelper.entity.Watchlist;
import com.das.stockhelper.repository.WatchlistRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class WatchlistService {

    private final WatchlistRepository watchlistRepository;

    @Transactional
    public Watchlist addToWatchlist(String code, String groupName) {
        Optional<Watchlist> existing = watchlistRepository.findByCodeAndGroupName(code, groupName);
        if (existing.isPresent()) {
            return existing.get();
        }
        Watchlist item = Watchlist.builder()
                .code(code)
                .addedDate(LocalDate.now())
                .groupName(groupName)
                .build();
        return watchlistRepository.save(item);
    }

    @Transactional
    public void removeFromWatchlist(String code, String groupName) {
        watchlistRepository.deleteByCodeAndGroupName(code, groupName);
    }

    public List<Watchlist> listAll() {
        return watchlistRepository.findAllByOrderByAddedDateDesc();
    }

    public List<Watchlist> listByGroup(String groupName) {
        return watchlistRepository.findByGroupName(groupName);
    }
}
