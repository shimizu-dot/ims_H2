package com.example.IMS.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.IMS.entity.OrderLine;

public interface OrderLineRepository extends JpaRepository<OrderLine, Long> {
    List<OrderLine> findByOrderIdOrderByIdAsc(Long orderId);
}
