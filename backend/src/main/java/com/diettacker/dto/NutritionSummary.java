package com.diettacker.dto;

import lombok.*;

import java.util.ArrayList;
import java.util.List;

/** 某日营养汇总：摄入 vs 目标 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class NutritionSummary {
    private String date;
    private TargetDto target = new TargetDto();
    private List<FoodItem> items = new ArrayList<>();
    private TargetDto intake = new TargetDto();
    private TargetDto remaining = new TargetDto();
    private TargetDto percent = new TargetDto();
}
