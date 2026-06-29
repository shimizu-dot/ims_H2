package com.example.IMS.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.IMS.entity.Stocktake;

public interface StocktakeRepository extends JpaRepository<Stocktake, Long> {
    List<Stocktake> findAllByOrderByCreatedAtDescIdDesc();
}
