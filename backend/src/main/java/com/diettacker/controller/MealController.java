package com.diettacker.controller;

import com.diettacker.dto.FoodItem;
import com.diettacker.dto.NutritionSummary;
import com.diettacker.entity.MealLog;
import com.diettacker.repository.MealLogRepository;
import com.diettacker.service.MealService;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/meals")
public class MealController {

    private final MealLogRepository mealLogRepository;
    private final MealService mealService;

    public MealController(MealLogRepository mealLogRepository, MealService mealService) {
        this.mealLogRepository = mealLogRepository;
        this.mealService = mealService;
    }

    @GetMapping
    public NutritionSummary summary(@RequestParam(required = false) String date) {
        LocalDate d = date == null ? LocalDate.now() : LocalDate.parse(date);
        return mealService.summary(d);
    }

    @PostMapping
    public MealLog add(@RequestBody MealLog log) {
        return mealService.add(log);
    }

    /** 批量保存（AI 识别结果 + 指定餐次） */
    @PostMapping("/batch")
    public List<MealLog> addBatch(@RequestBody Map<String, Object> body) {
        String date = (String) body.getOrDefault("date", LocalDate.now().toString());
        String mealType = (String) body.getOrDefault("mealType", "正餐");
        List<Map<String, Object>> items = (List<Map<String, Object>>) body.get("items");
        LocalDate d = LocalDate.parse(date);
        return items.stream().map(m -> {
            MealLog log = new MealLog();
            log.setDate(d);
            log.setMealType(mealType);
            log.setFoodName((String) m.get("name"));
            log.setAmount(toDouble(m.get("amount")));
            log.setUnit((String) m.getOrDefault("unit", "克"));
            log.setCalories(toDouble(m.get("calories")));
            log.setProtein(toDouble(m.get("protein")));
            log.setFat(toDouble(m.get("fat")));
            log.setCarbs(toDouble(m.get("carbs")));
            log.setFiber(toDouble(m.get("fiber")));
            return mealService.add(log);
        }).toList();
    }

    /** 录入时按关键词检索历史吃过的食物（q 为空返回最近记录） */
    @GetMapping("/history")
    public List<FoodItem> history(@RequestParam(required = false) String q) {
        return mealService.history(q);
    }

    /** 修改已记录项的重量（营养按比例重算） */
    @PutMapping("/{id}")
    public MealLog updateAmount(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return mealService.updateAmount(id, toDouble(body.get("amount")));
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        mealLogRepository.deleteById(id);
    }

    private Double toDouble(Object o) {
        if (o == null) return null;
        if (o instanceof Number n) return n.doubleValue();
        try {
            return Double.parseDouble(String.valueOf(o));
        } catch (Exception e) {
            return null;
        }
    }
}
