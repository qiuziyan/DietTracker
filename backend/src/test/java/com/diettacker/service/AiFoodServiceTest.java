package com.diettacker.service;

import com.diettacker.dto.FoodItem;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class AiFoodServiceTest {

    private AiFoodService service;

    @BeforeEach
    void setUp() {
        FoodCompositionTable table = new FoodCompositionTable();
        table.load();
        service = new AiFoodService(null, table);
    }

    @SuppressWarnings("unchecked")
    private List<FoodItem> ground(List<Map<String, Object>> raw) throws Exception {
        Method m = AiFoodService.class.getDeclaredMethod("groundItems", List.class);
        m.setAccessible(true);
        return (List<FoodItem>) m.invoke(service, raw);
    }

    @Test
    void keepsAiNutritionWhenProvided() throws Exception {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("name", "熟去皮鸡腿肉");
        item.put("food", "熟去皮鸡腿肉");
        item.put("grams", 200);
        item.put("cooking", "蒸");
        item.put("oilGrams", 0);
        item.put("calories", 350.0);
        item.put("protein", 48.0);
        item.put("fat", 15.0);
        item.put("carbs", 2.0);
        item.put("fiber", 0.0);

        List<FoodItem> items = ground(List.of(item));
        assertEquals(1, items.size());
        FoodItem out = items.get(0);
        assertEquals("ai", out.getSource(), "AI 给出完整营养时应保留 AI 数值");
        assertEquals(350.0, out.getCalories(), 0.01);
        assertEquals(48.0, out.getProtein(), 0.01);
        assertEquals(15.0, out.getFat(), 0.01);
    }

    @Test
    void textMatchesTableFirstWithoutCallingAi() {
        // 未配置任何 AI Key 也能解析：说明文字先走成分表匹配，不依赖 AI
        List<FoodItem> items = service.parseText("200克水煮的去皮鸡腿肉，另外一碗米饭");
        assertEquals(2, items.size());
        assertEquals("生去皮鸡腿肉", items.get(0).getMatchedName());
        assertEquals("table", items.get(0).getSource());
        assertEquals(200.0, items.get(0).getAmount(), 0.01);
        assertEquals(239.0, items.get(0).getCalories(), 0.5);
        assertEquals("米饭", items.get(1).getMatchedName());
        assertEquals(200.0, items.get(1).getAmount(), 0.01);
        assertEquals(233.4, items.get(1).getCalories(), 0.5);
    }

    @Test
    void textTableParsesChineseUnitsAndMultipleItems() {
        List<FoodItem> items = service.parseText("两个水煮蛋和半碗米饭");
        assertEquals(2, items.size());
        assertEquals("水煮蛋", items.get(0).getMatchedName());
        assertEquals(100.0, items.get(0).getAmount(), 0.01);
        assertEquals("米饭", items.get(1).getMatchedName());
        assertEquals(100.0, items.get(1).getAmount(), 0.01);
    }

    @Test
    void fallsBackToTableOnlyWhenAiNutritionMissing() throws Exception {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("name", "去皮鸡腿肉");
        item.put("food", "鸡腿肉");
        item.put("grams", 200);
        item.put("cooking", "蒸");
        item.put("oilGrams", 0);

        List<FoodItem> items = ground(List.of(item));
        assertEquals(1, items.size());
        FoodItem out = items.get(0);
        assertEquals("table", out.getSource());
        assertEquals("生去皮鸡腿肉", out.getMatchedName());
        assertEquals(239.0, out.getCalories(), 0.5);
        assertEquals(9.0, out.getFat(), 0.5);
    }
}