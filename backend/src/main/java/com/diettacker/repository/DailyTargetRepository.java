package com.diettacker.repository;

import com.diettacker.entity.DailyTarget;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Optional;

public interface DailyTargetRepository extends JpaRepository<DailyTarget, Long> {
    Optional<DailyTarget> findByDate(LocalDate date);

    /** 某日（含）之前最近一次设置的目标，用于每日目标「从上一日继承」 */
    Optional<DailyTarget> findTopByDateLessThanEqualOrderByDateDesc(LocalDate date);
}
