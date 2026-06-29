package com.example.IMS.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.example.IMS.model.ShelfListRow;

@Mapper
public interface ShelfPagingMapper {

    @Select("""
            SELECT COUNT(*)
            FROM shelf_locations
            """)
    long countAll();

    @Select("""
            SELECT
              id,
              shelf_name AS shelfName,
              shelf_number AS shelfNumber
            FROM shelf_locations
            ORDER BY shelf_name ASC, shelf_number ASC
            LIMIT #{limit} OFFSET #{offset}
            """)
    List<ShelfListRow> findPage(@Param("limit") int limit, @Param("offset") long offset);
}
