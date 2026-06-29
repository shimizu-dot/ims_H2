package com.example.IMS.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.IMS.entity.Tag;

public interface TagRepository extends JpaRepository<Tag, Long> {
}
