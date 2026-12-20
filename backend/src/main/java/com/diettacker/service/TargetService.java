package com.diettacker.service;

import com.diettacker.entity.DailyTarget;
import com.diettacker.repository.DailyTargetRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;

@Service
public class TargetService {

    private final DailyTargetRepository targetRepository;

    public TargetService(DailyTargetRepository targetRepository) {
        this.targetRepository = targetRepository;
    }

    /**
     * 某日生效的每日营养目标：
     * 当日有单独设置则用当日；否则沿用此前最近一次设置（从上一日继承）；从未设置过时返回 null。
     */
    public DailyTarget effective(LocalDate date) {
        return targetRepository.findTopByDateLessThanEqualOrderByDateDesc(date).orElse(null);
    }
}