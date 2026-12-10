package com.hiretrail.repository;

import com.hiretrail.entity.StatusHistory;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HistoryRepository extends JpaRepository<StatusHistory, Long> {
    List<StatusHistory> findByApplicationIdAndApplicationUserIdOrderByChangedAtAscIdAsc(long appId, long userId);
    List<StatusHistory> findByApplicationUserIdOrderByChangedAtAscIdAsc(long userId);
}
