package com.example.IMS.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.IMS.entity.ProductSupplier;

public interface ProductSupplierRepository extends JpaRepository<ProductSupplier, Long> {
    List<ProductSupplier> findByProductId(Long productId);
    List<ProductSupplier> findByProductIdOrderByPrimarySupplierDescIdAsc(Long productId);
    List<ProductSupplier> findBySupplierId(Long supplierId);
    boolean existsByProductIdAndSupplierId(Long productId, Long supplierId);
    void deleteByProductId(Long productId);
}
