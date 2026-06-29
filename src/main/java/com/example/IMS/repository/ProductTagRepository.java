package com.example.IMS.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.IMS.entity.ProductTag;

public interface ProductTagRepository extends JpaRepository<ProductTag, Long> {
}
