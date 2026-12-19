package com.diettacker.service;

import com.diettacker.dto.TargetDto;
import com.diettacker.entity.UserProfile;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.Period;
import java.util.Map;

@Service
public class NutritionService {

    /** 活动水平 -> 活动系数 */
    private static final Map<String, Double> ACTIVITY = Map.of(
            "sedentary", 1.2,
            "light", 1.375,
            "moderate", 1.55,
            "active", 1.725
    );

    /** 计算年龄 */
    public int age(UserProfile p) {
        if (p.getBirthDate() == null) return 30;
        return Period.between(p.getBirthDate(), LocalDate.now()).getYears();
    }

    /** Mifflin-St Jeor 基础代谢 BMR */
    public double bmr(UserProfile p) {
        int a = age(p);
        double h = p.getHeightCm() == null ? 170 : p.getHeightCm();
        double w = p.getWeightKg() == null ? 65 : p.getWeightKg();
        if ("女".equals(p.getGender())) {
            return 10 * w + 6.25 * h - 5 * a - 161;
        }
        return 10 * w + 6.25 * h - 5 * a + 5;
    }

    /** 每日总消耗 TDEE */
    public double tdee(UserProfile p) {
        double factor = ACTIVITY.getOrDefault(p.getActivityLevel(), 1.375);
        return bmr(p) * factor;
    }

    /**
     * 根据身高体重生成每日营养素目标（可被用户修改）。
     * 默认：蛋白质 1.8g/kg，脂肪 25% 热量，碳水补足剩余，纤维 25g。
     */
    public TargetDto defaultTarget(UserProfile p) {
        double calories = tdee(p);
        double weight = p.getWeightKg() == null ? 65 : p.getWeightKg();
        double protein = weight * 1.8;
        double fat = calories * 0.25 / 9;
        double carbs = (calories - protein * 4 - fat * 9) / 4;
        double fiber = 25.0;
        return new TargetDto(round(calories), round(protein), round(fat), round(Math.max(0, carbs)), fiber);
    }

    private double round(double v) {
        return Math.round(v * 10.0) / 10.0;
    }
}
