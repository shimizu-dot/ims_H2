package com.example.IMS.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.example.IMS.model.ProductListRow;

@Mapper
public interface ProductPagingMapper {

    @Select("""
            SELECT COUNT(*)
            FROM products
            WHERE deleted = false
            """)
    long countAll();

    @Select("""
            SELECT
              p.id,
              p.jan_code AS janCode,
              p.product_name AS productName,
              p.spec,
              p.image_path AS imagePath,
              p.base_stock_qty AS baseStockQty,
              p.discontinued AS discontinued,
              p.ec_check AS ecCheck,
              COALESCE(ib.current_qty, 0) AS currentQty
            FROM products p
            LEFT JOIN inventory_balances ib ON ib.product_id = p.id
            WHERE p.deleted = false
            ORDER BY ${sortColumn} ${sortDirection}, p.id DESC
            LIMIT #{limit} OFFSET #{offset}
            """)
    List<ProductListRow> findPage(@Param("limit") int limit,
                                  @Param("offset") long offset,
                                  @Param("sortColumn") String sortColumn,
                                  @Param("sortDirection") String sortDirection);
}
