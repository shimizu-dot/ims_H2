package com.example.IMS.repository;

import java.util.Optional;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.IMS.entity.Product;

public interface ProductRepository extends JpaRepository<Product, Long> {
    Optional<Product> findTopByOrderByIdDesc();
    Optional<Product> findByJanCode(String janCode);
    List<Product> findByEcCheckTrueAndDeletedFalseAndDiscontinuedFalseOrderByProductNameAsc();

    boolean existsByProductCode(String productCode);

    boolean existsByJanCode(String janCode);

    boolean existsByJanCodeAndIdNot(String janCode, Long id);
}
