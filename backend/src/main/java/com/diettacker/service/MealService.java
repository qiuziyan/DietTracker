package com.diettacker.service;

import com.diettacker.dto.FoodItem;
import com.diettacker.dto.NutritionSummary;
import com.diettacker.dto.TargetDto;
import com.diettacker.entity.DailyTarget;
import com.diettacker.entity.MealLog;
import com.diettacker.repository.MealLogRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class MealService {

    private final MealLogRepository mealLogRepository;
    private final TargetService targetService;

    public MealService(MealLogRepository mealLogRepository, TargetService targetService) {
        this.mealLogRepository = mealLogRepository;
        this.targetService = targetService;
    }

    /** 保存一条饮食记录 */
    public MealLog add(MealLog log) {
        if (log.getDate() == null) log.setDate(LocalDate.now());
        if (log.getMealType() == null) log.setMealType("正餐");
        return mealLogRepository.save(log);
    }

    /** 修改已记录项的重量，并按 新重量/原重量 等比重算热量与营养素 */
    @Transactional
    public MealLog updateAmount(Long id, Double newAmount) {
        if (newAmount == null || newAmount <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "重量需大于 0");
        }
        MealLog log = mealLogRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "记录不存在"));
        double old = nz(log.getAmount());
        if (old > 0) {
            double k = newAmount / old;
            log.setCalories(scale(log.getCalories(), k));
            log.setProtein(scale(log.getProtein(), k));
            log.setFat(scale(log.getFat(), k));
            log.setCarbs(scale(log.getCarbs(), k));
            log.setFiber(scale(log.getFiber(), k));
        }
        log.setAmount(r(newAmount));
        return mealLogRepository.save(log);
    }

    private Double scale(Double v, double k) {
        return v == null ? null : r(nz(v) * k);
    }

    /** 历史常吃食物：按名称去重保留最近一次记录，最多 8 条 */
    public List<FoodItem> history(String q) {
        String kw = q == null ? "" : q.trim();
        List<MealLog> logs = kw.isEmpty()
                ? mealLogRepository.findTop60ByOrderByDateDescIdDesc()
                : mealLogRepository.findTop60ByFoodNameContainingIgnoreCaseOrderByDateDescIdDesc(kw);
        Map<String, FoodItem> seen = new LinkedHashMap<>();
        for (MealLog l : logs) {
            String name = l.getFoodName();
            if (name == null || name.isBlank() || seen.containsKey(name)) continue;
            seen.put(name, new FoodItem(name, l.getAmount(), l.getUnit(),
                    l.getCalories(), l.getProtein(), l.getFat(), l.getCarbs(), l.getFiber()));
            if (seen.size() >= 8) break;
        }
        return new ArrayList<>(seen.values());
    }

    /** 某日营养汇总 */
    public NutritionSummary summary(LocalDate date) {
        NutritionSummary s = new NutritionSummary();
        s.setDate(date.toString());

        DailyTarget t = targetService.effective(date);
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
