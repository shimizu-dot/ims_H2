package com.example.IMS.repository;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.example.IMS.entity.StockMovement;

public interface StockMovementRepository extends JpaRepository<StockMovement, Long> {
    List<StockMovement> findByOccurredAtBetweenOrderByOccurredAtDescIdDesc(LocalDateTime from, LocalDateTime to);
    Page<StockMovement> findByOccurredAtBetween(LocalDateTime from, LocalDateTime to, Pageable pageable);
    List<StockMovement> findByOccurredAtBetweenOrderByOccurredAtAscIdAsc(LocalDateTime from, LocalDateTime to);
    List<StockMovement> findByProductIdAndMovementTypeOrderByOccurredAtDescIdDesc(Long productId, String movementType);
}
