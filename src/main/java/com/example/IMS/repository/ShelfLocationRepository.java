package com.example.IMS.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.IMS.entity.ShelfLocation;

public interface ShelfLocationRepository extends JpaRepository<ShelfLocation, Long> {
    List<ShelfLocation> findAllByOrderByShelfNameAscShelfNumberAsc();

    boolean existsByShelfNameAndShelfNumber(String shelfName, Integer shelfNumber);
}
