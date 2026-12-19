package com.diettacker.dto;

import lombok.*;

/**
 * 单条食物（含营养估算），用于 AI 识别结果与手动录入。
 * id / mealType 仅在「某日汇总」返回时填充，用于按餐次分组展示与删除。
 */
@Data
@NoArgsConstructor
public class FoodItem {
    private Long id;
    private String mealType;
    private String name;
    private Double amount;
    private String unit;
    private Double calories;
    private Double protein;
    private Double fat;
    private Double carbs;
    private Double fiber;

    /** 供 AI 解析 / 识别结果使用的 8 参数构造（无 id、mealType） */
    public FoodItem(String name, Double amount, String unit, Double calories,
                    Double protein, Double fat, Double carbs, Double fiber) {
        this.name = name;
        this.amount = amount;
        this.unit = unit;
        this.calories = calories;
        this.protein = protein;
        this.fat = fat;
        this.carbs = carbs;
        this.fiber = fiber;
    }
}
