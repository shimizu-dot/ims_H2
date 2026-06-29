package com.example.IMS.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.example.IMS.model.SupplierListRow;

@Mapper
public interface SupplierPagingMapper {

    @Select("""
            SELECT COUNT(*)
            FROM suppliers
            """)
    long countAll();

    @Select("""
            SELECT
              id,
              name,
              phone,
              email,
              contact_person AS contactPerson
            FROM suppliers
            ORDER BY ${sortColumn} ${sortDirection}, id DESC
            LIMIT #{limit} OFFSET #{offset}
            """)
    List<SupplierListRow> findPage(@Param("limit") int limit,
                                   @Param("offset") long offset,
                                   @Param("sortColumn") String sortColumn,
                                   @Param("sortDirection") String sortDirection);
}
