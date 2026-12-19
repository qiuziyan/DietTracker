package com.diettacker.dto;

import lombok.*;

/** 每日营养目标 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class TargetDto {
    private Double calories;
    private Double protein;
    private Double fat;
    private Double carbs;
    private Double fiber;
}
