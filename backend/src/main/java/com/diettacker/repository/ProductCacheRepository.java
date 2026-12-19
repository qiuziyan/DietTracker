package com.diettacker.repository;

import com.diettacker.entity.ProductCache;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ProductCacheRepository extends JpaRepository<ProductCache, Long> {
    Optional<ProductCache> findByCode(String code);
}