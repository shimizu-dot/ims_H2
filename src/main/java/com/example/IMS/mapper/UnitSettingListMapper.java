package com.example.IMS.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.example.IMS.entity.UnitSetting;

@Mapper
public interface UnitSettingListMapper {

    @Select("""
            SELECT
              id,
              unit_name AS unitName,
              deleted,
              created_at AS createdAt,
              created_by AS createdBy,
              updated_at AS updatedAt,
              updated_by AS updatedBy
            FROM unit_settings
            WHERE deleted = false
            ORDER BY ${sortColumn} ${sortDirection}, id ASC
            """)
    List<UnitSetting> findAllSorted(@Param("sortColumn") String sortColumn,
                                    @Param("sortDirection") String sortDirection);
}

