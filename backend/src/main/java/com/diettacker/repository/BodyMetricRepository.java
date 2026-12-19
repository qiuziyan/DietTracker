package com.diettacker.repository;

import com.diettacker.entity.BodyMetric;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface BodyMetricRepository extends JpaRepository<BodyMetric, Long> {
    Optional<BodyMetric> findByDate(LocalDate date);
    List<BodyMetric> findByDateBetweenOrderByDateAsc(LocalDate start, LocalDate end);
}
