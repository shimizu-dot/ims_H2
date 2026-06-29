package com.example.IMS.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.IMS.entity.Todo;

public interface TodoRepository extends JpaRepository<Todo, Long> {
}
