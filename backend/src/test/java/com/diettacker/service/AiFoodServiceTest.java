package com.diettacker.service;

import com.diettacker.dto.FoodItem;
import com.diettacker.dto.RecognizeResult;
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

    private RecognizeResult parseResult(String content, String note) throws Exception {
        Method m = AiFoodService.class.getDeclaredMethod("parseRecognizeResult", String.class, String.class);
        m.setAccessible(true);
        return (RecognizeResult) m.invoke(service, content, note);
    }

    @Test
    void photoResultCarriesAnalysisAndItems() throws Exception {
        String content = "{\"analysis\":\"识别到米饭约 180 克，蒸制未额外加油。\",\"items\":[{\"name\":\"米饭\",\"food\":\"米饭\",\"grams\":180,\"cooking\":\"蒸\",\"oilGrams\":0,\"confidence\":\"high\",\"calories\":209,\"protein\":4.7,\"fat\":0.5,\"carbs\":46.6,\"fiber\":0.5}]}";
        RecognizeResult r = parseResult(content, "");
        assertNotNull(r.getAnalysis());
        assertEquals("识别到米饭约 180 克，蒸制未额外加油。", r.getAnalysis());
        assertEquals(1, r.getItems().size());
        assertEquals("米饭", r.getItems().get(0).getName());
        assertEquals(209.0, r.getItems().get(0).getCalories(), 0.01);
    }

    @Test
    void photoResultToleratesPlainArray() throws Exception {
        String content = "[{\"name\":\"水煮蛋\",\"food\":\"水煮蛋\",\"grams\":50,\"cooking\":\"煮\",\"oilGrams\":0,\"confidence\":\"high\",\"calories\":72,\"protein\":6.3,\"fat\":4.8,\"carbs\":0.5,\"fiber\":0}]";
        RecognizeResult r = parseResult(content, "");
        assertEquals(1, r.getItems().size());
        assertTrue(r.getAnalysis() != null && !r.getAnalysis().isBlank(), "模型只返回数组时应补默认分析说明");
    }

    @Test
    void photoResultAppliesSkinlessNote() throws Exception {
        String content = "{\"analysis\":\"带皮鸡腿\",\"items\":[{\"name\":\"鸡腿\",\"food\":\"鸡腿\",\"grams\":150,\"cooking\":\"卤\",\"oilGrams\":0,\"confidence\":\"medium\",\"calories\":300,\"protein\":25,\"fat\":20,\"carbs\":3,\"fiber\":0}]}";
        RecognizeResult r = parseResult(content, "去了皮，只吃了一半");
        assertEquals("去皮鸡腿肉", r.getItems().get(0).getName());
    }
}
