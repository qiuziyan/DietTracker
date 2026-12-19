package com.diettacker.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;

@Entity
@Table(name = "meal_log")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class MealLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 记录日期 */
    private LocalDate date;

    /** 餐次：早餐 / 午餐 / 晚餐 / 加餐 */
    private String mealType;

    /** 食物名称 */
    private String foodName;

    /** 份量数值 */
    private Double amount;

    /** 单位：g / ml / 份 / 个 / 片 等 */
    private String unit;

    private Double calories;
    private Double protein;
    private Double fat;
    private Double carbs;
    private Double fiber;
}
