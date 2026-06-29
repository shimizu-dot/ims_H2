package com.example.IMS.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.IMS.entity.Supplier;

public interface SupplierRepository extends JpaRepository<Supplier, Long> {
    boolean existsByName(String name);

    boolean existsByNameAndIdNot(String name, Long id);

    java.util.List<Supplier> findByDeletedFalseOrderByNameAsc();
}
