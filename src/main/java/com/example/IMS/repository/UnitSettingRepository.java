package com.example.IMS.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.IMS.entity.UnitSetting;

public interface UnitSettingRepository extends JpaRepository<UnitSetting, Long> {
    List<UnitSetting> findByDeletedFalseOrderByUnitNameAsc();

    boolean existsByUnitNameAndDeletedFalse(String unitName);

    boolean existsByUnitNameAndDeletedFalseAndIdNot(String unitName, Long id);
}
