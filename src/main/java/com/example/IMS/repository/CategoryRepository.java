package com.example.IMS.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.IMS.entity.Category;

public interface CategoryRepository extends JpaRepository<Category, Long> {
    List<Category> findByDeletedFalseOrderByCategoryNameAsc();

    boolean existsByCategoryNameAndDeletedFalse(String categoryName);

    boolean existsByCategoryNameAndDeletedFalseAndIdNot(String categoryName, Long id);
}
