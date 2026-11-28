package com.umut.walletapi.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import com.umut.walletapi.entity.User;


public interface UserRepository extends JpaRepository<User, Long> {

    boolean existsByEmail(String email);
}
