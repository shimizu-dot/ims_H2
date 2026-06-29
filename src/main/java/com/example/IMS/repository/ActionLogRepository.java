package com.example.IMS.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.IMS.entity.ActionLog;

public interface ActionLogRepository extends JpaRepository<ActionLog, Long> {
}
