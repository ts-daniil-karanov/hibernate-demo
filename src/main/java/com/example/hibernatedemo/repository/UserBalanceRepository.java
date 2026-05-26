package com.example.hibernatedemo.repository;

import com.example.hibernatedemo.entity.UserBalance;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserBalanceRepository extends JpaRepository<UserBalance, Long> {
}
