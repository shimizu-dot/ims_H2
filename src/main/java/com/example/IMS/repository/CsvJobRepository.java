package com.example.IMS.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.IMS.entity.CsvJob;

public interface CsvJobRepository extends JpaRepository<CsvJob, Long> {
}
