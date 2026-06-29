package com.example.IMS.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.IMS.entity.User;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByUserCodeAndActiveTrue(String userCode);

    Optional<User> findByUserCode(String userCode);

    boolean existsByUserCode(String userCode);
}
