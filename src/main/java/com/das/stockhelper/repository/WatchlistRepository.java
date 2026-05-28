package com.das.stockhelper.repository;

import com.das.stockhelper.entity.Watchlist;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface WatchlistRepository extends JpaRepository<Watchlist, Long> {
    List<Watchlist> findByGroupName(String groupName);
    Optional<Watchlist> findByCodeAndGroupName(String code, String groupName);
    List<Watchlist> findAllByOrderByAddedDateDesc();
    void deleteByCodeAndGroupName(String code, String groupName);
}
