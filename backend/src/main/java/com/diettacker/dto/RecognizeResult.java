package com.diettacker.dto;

import lombok.*;

import java.util.List;

/**
 * 照片识别结果：items 为识别出的食物列表，analysis 为 AI 给出的文字分析说明。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RecognizeResult {
    private List<FoodItem> items;
    private String analysis;
}
