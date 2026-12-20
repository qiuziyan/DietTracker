package com.diettacker.repository;

import com.diettacker.entity.MealLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface MealLogRepository extends JpaRepository<MealLog, Long> {
    List<MealLog> findByDateOrderByMealType(LocalDate date);
    void deleteByDate(LocalDate date);

    /** 最近记录（用于录入时的历史食物联想） */
    List<MealLog> findTop60ByOrderByDateDescIdDesc();

    /** 按名称模糊匹配历史记录（不区分大小写） */
    List<MealLog> findTop60ByFoodNameContainingIgnoreCaseOrderByDateDescIdDesc(String keyword);
}
