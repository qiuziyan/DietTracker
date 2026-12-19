package com.diettacker.service;

import com.diettacker.dto.FoodItem;
import com.diettacker.dto.NutritionSummary;
import com.diettacker.dto.TargetDto;
import com.diettacker.entity.DailyTarget;
import com.diettacker.entity.MealLog;
import com.diettacker.repository.DailyTargetRepository;
import com.diettacker.repository.MealLogRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
public class MealService {

    private final MealLogRepository mealLogRepository;
    private final DailyTargetRepository targetRepository;

    public MealService(MealLogRepository mealLogRepository, DailyTargetRepository targetRepository) {
        this.mealLogRepository = mealLogRepository;
        this.targetRepository = targetRepository;
    }

    /** 保存一条饮食记录 */
    public MealLog add(MealLog log) {
        if (log.getDate() == null) log.setDate(LocalDate.now());
        if (log.getMealType() == null) log.setMealType("正餐");
        return mealLogRepository.save(log);
    }

    /** 某日营养汇总 */
    public NutritionSummary summary(LocalDate date) {
        NutritionSummary s = new NutritionSummary();
        s.setDate(date.toString());

        DailyTarget t = targetRepository.findByDate(date).orElse(null);
        if (t != null) {
            s.setTarget(new TargetDto(t.getCalories(), t.getProtein(), t.getFat(), t.getCarbs(), t.getFiber()));
        }

        List<MealLog> logs = mealLogRepository.findByDateOrderByMealType(date);
        double kcal = 0, protein = 0, fat = 0, carbs = 0, fiber = 0;
        List<FoodItem> items = new ArrayList<>();
        for (MealLog l : logs) {
            FoodItem item = new FoodItem(l.getFoodName(), l.getAmount(), l.getUnit(),
                    l.getCalories(), l.getProtein(), l.getFat(), l.getCarbs(), l.getFiber());
            item.setId(l.getId());
            item.setMealType(l.getMealType());
            items.add(item);
            kcal += nz(l.getCalories());
            protein += nz(l.getProtein());
            fat += nz(l.getFat());
            carbs += nz(l.getCarbs());
            fiber += nz(l.getFiber());
        }
        s.setItems(items);
        s.setIntake(new TargetDto(r(kcal), r(protein), r(fat), r(carbs), r(fiber)));

        TargetDto target = s.getTarget();
        s.setRemaining(new TargetDto(
                target.getCalories() == null ? null : r(target.getCalories() - kcal),
                target.getProtein() == null ? null : r(target.getProtein() - protein),
                target.getFat() == null ? null : r(target.getFat() - fat),
                target.getCarbs() == null ? null : r(target.getCarbs() - carbs),
                target.getFiber() == null ? null : r(target.getFiber() - fiber)));

        s.setPercent(new TargetDto(
                pct(kcal, target.getCalories()), pct(protein, target.getProtein()),
                pct(fat, target.getFat()), pct(carbs, target.getCarbs()), pct(fiber, target.getFiber())));
        return s;
    }

    private double nz(Double v) {
        return v == null ? 0 : v;
    }

    private double r(double v) {
        return Math.round(v * 10.0) / 10.0;
    }

    private Double pct(double intake, Double target) {
        if (target == null || target <= 0) return null;
        return r(intake / target * 100);
    }
}
