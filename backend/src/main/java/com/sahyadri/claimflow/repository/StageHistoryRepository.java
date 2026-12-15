package com.sahyadri.claimflow.repository;

import com.sahyadri.claimflow.entity.StageHistory;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StageHistoryRepository extends JpaRepository<StageHistory, Long> {
}