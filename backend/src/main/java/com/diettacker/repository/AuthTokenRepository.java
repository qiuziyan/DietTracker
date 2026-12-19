package com.diettacker.repository;

import com.diettacker.entity.AuthToken;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;

public interface AuthTokenRepository extends JpaRepository<AuthToken, String> {
    void deleteByExpiresAtBefore(LocalDateTime time);
    void deleteByUserId(Long userId);
}
