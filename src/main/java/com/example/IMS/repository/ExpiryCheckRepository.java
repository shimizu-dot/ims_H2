package com.example.IMS.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.IMS.entity.ExpiryCheck;

public interface ExpiryCheckRepository extends JpaRepository<ExpiryCheck, Long> {
    Optional<ExpiryCheck> findByProductIdAndExpiryDate(Long productId, LocalDate expiryDate);
    List<ExpiryCheck> findByCheckedFalseOrderByExpiryDateAscIdAsc();
    List<ExpiryCheck> findAllByOrderByExpiryDateAscIdAsc();
}
