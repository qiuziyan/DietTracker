package com.diettacker.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 标准食物成分表（每 100 克可食部）。
 * 数据来自 classpath:food-data/food-composition.json，参考《中国食物成分表》标准版第 6 版与常见家常菜均值整理。
 * AI 只负责识别菜名、估算克数与烹调油，营养数值由本表换算，保证热量与三大营养素一致。
 */
@Component
public class FoodCompositionTable {

    private static final Logger log = LoggerFactory.getLogger(FoodCompositionTable.class);

    public static class Entry {
        public String name;
        public List<String> aliases = new ArrayList<>();
        public double kcal;
        public double protein;
        public double fat;
        public double carbs;
        public double fiber;
        public boolean dish;

        public double[] per100() {
            return new double[]{kcal, protein, fat, carbs, fiber};
        }
    }

    public static class Match {
        public final Entry entry;
        public final String term;

        public Match(Entry entry, String term) {
            this.entry = entry;
            this.term = term;
        }
    }

    private final List<Entry> entries = new ArrayList<>();
    /** 归一化后的名称/别名 -> Entry，用于精确匹配 */
    private final Map<String, Entry> exactIndex = new HashMap<>();
    /** 所有可匹配词（名称+别名），按长度从长到短，用于包含匹配 */
    private final List<Map.Entry<String, Entry>> containsList = new ArrayList<>();

    private final ObjectMapper mapper = new ObjectMapper();

    @PostConstruct
    public void load() {
        try (InputStream in = getClass().getResourceAsStream("/food-data/food-composition.json")) {
            if (in == null) {
                log.warn("未找到 food-composition.json，成分表为空");
                return;
            }
            JsonNode root = mapper.readTree(in);
            JsonNode items = root.get("items");
            if (items == null || !items.isArray()) return;
            for (JsonNode n : items) {
                if (!n.isArray() || n.size() < 8) continue;
                Entry e = new Entry();
                e.name = n.get(0).asText().trim();
                String aliasStr = n.get(1).asText("");
                if (!aliasStr.isBlank()) {
                    for (String a : aliasStr.split("\\|")) {
                        String t = a.trim();
                        if (!t.isEmpty() && !t.equals(e.name)) e.aliases.add(t);
                    }
                }
                e.kcal = n.get(2).asDouble();
                e.protein = n.get(3).asDouble();
                e.fat = n.get(4).asDouble();
                e.carbs = n.get(5).asDouble();
                e.fiber = n.get(6).asDouble();
                e.dish = "dish".equalsIgnoreCase(n.get(7).asText());
                entries.add(e);
                addTerm(e.name, e);
                for (String a : e.aliases) addTerm(a, e);
            }
            containsList.sort((a, b) -> Integer.compare(b.getKey().length(), a.getKey().length()));
            log.info("食物成分表加载完成: {} 种食物, {} 个匹配词", entries.size(), containsList.size());
        } catch (Exception ex) {
            log.error("加载食物成分表失败: {}", ex.toString());
        }
    }

    private void addTerm(String term, Entry e) {
        String norm = normalize(term);
        if (norm.isEmpty()) return;
        exactIndex.putIfAbsent(norm, e);
        containsList.add(Map.entry(norm, e));
    }

    public int size() {
        return entries.size();
    }

    /** 归一化：全角转半角、去空白、转小写（保留括号内状态词，如 生/熟、带皮/去皮） */
    private String normalize(String s) {
        if (s == null) return "";
        String t = Normalizer.normalize(s, Normalizer.Form.NFKC);
        t = t.replaceAll("\\s+", "").trim();
        return t.toLowerCase();
    }

    /** 查询中的状态限定词与候选条目冲突时跳过该候选（如 去皮 vs 带皮、熟 vs 生、瘦 vs 五花/肥、全脂 vs 脱脂） */
    private boolean conflicts(String q, Entry e) {
        String n = normalize(e.name);
        boolean skinless = q.contains("去皮") || q.contains("去骨") || q.contains("不吃皮");
        if (skinless && (n.contains("带皮") || n.contains("鸡皮") || n.contains("猪皮"))) return true;
        if (q.contains("带皮") && !skinless && n.contains("去皮")) return true;
        boolean cooked = q.contains("熟") && !q.contains("生");
        if (cooked && n.startsWith("生")) return true;
        boolean raw = q.matches(".*(生鸡肉|生鸡腿|生鸡胸|生猪肉|生牛肉|生羊肉|生鸡蛋|生大米|生米|生的).*") && !q.contains("熟");
        if (raw && n.startsWith("熟")) return true;
        boolean lean = q.contains("瘦") || q.contains("低脂");
        if (lean && (n.contains("五花") || n.contains("肥") || n.contains("全脂") || n.contains("奶油"))) return true;
        if (q.contains("肥") && !q.contains("瘦") && n.contains("瘦")) return true;
        if (q.contains("全脂") && n.contains("脱脂")) return true;
        if (q.contains("脱脂") && n.contains("全脂")) return true;
        return false;
    }

    /**
     * 匹配食物：优先级 精确名称/别名 > 包含匹配（最长词优先）；带状态限定词时跳过冲突条目。
     * 匹配不到返回 null。
     */
    public Match match(String query) {
        if (query == null || query.isBlank() || entries.isEmpty()) return null;
        String q = normalize(query);
        if (q.isEmpty()) return null;

        Entry exact = exactIndex.get(q);
        if (exact != null && !conflicts(q, exact)) return new Match(exact, q);

        // 查询里带修饰词：如「清炒油麦菜」「自制番茄炒蛋」——包含匹配取最长词
        for (Map.Entry<String, Entry> t : containsList) {
            String term = t.getKey();
            if (term.length() >= 2 && q.contains(term) && !conflicts(q, t.getValue())) {
                return new Match(t.getValue(), term);
            }
        }
        // 反向：查询词是表内词的一部分，如「卤鸡腿」->「鸡腿」
        if (q.length() >= 2) {
            for (Map.Entry<String, Entry> t : containsList) {
                String term = t.getKey();
                if (term.length() >= 2 && term.length() > q.length() && term.contains(q) && !conflicts(q, t.getValue())) {
                    return new Match(t.getValue(), t.getKey());
                }
            }
        }
        return null;
    }
}