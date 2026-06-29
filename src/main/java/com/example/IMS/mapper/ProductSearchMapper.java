package com.example.IMS.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.example.IMS.model.ProductSearchRow;

@Mapper
public interface ProductSearchMapper {

    @Select("""
            <script>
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
            <if test='janCode != null and janCode != ""'>
              AND p.jan_code LIKE CONCAT('%', #{janCode}, '%')
            </if>
            <if test='productName != null and productName != ""'>
              AND p.product_name LIKE CONCAT('%', #{productName}, '%')
            </if>
            ORDER BY p.id DESC
            </script>
            """)
    List<ProductSearchRow> search(@Param("janCode") String janCode,
                                  @Param("productName") String productName);
}
