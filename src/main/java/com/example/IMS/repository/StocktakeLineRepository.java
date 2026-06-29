package com.example.IMS.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.IMS.entity.StocktakeLine;

public interface StocktakeLineRepository extends JpaRepository<StocktakeLine, Long> {
    List<StocktakeLine> findByStocktakeIdOrderByIdAsc(Long stocktakeId);
    Optional<StocktakeLine> findByStocktakeIdAndProductId(Long stocktakeId, Long productId);
    void deleteByStocktakeId(Long stocktakeId);
}
