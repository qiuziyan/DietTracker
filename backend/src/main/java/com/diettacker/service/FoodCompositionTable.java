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

    /** 归一化：全角转半角、去空白、去括号内备注、转小写 */
    private String normalize(String s) {
        if (s == null) return "";
        String t = Normalizer.normalize(s, Normalizer.Form.NFKC);
        t = t.replaceAll("\\s+", "").trim();
        // 去掉尾部括号备注，如「米饭(一碗)」「鸡蛋（约 1 个）」
        t = t.replaceAll("[（(][^）)]*[）)]$", "");
        return t.toLowerCase();
    }

    /**
     * 匹配食物：优先级 精确名称/别名 > 去掉括号后再精确 > 包含匹配（最长词优先）。
     * 匹配不到返回 null。
     */
    public Match match(String query) {
        if (query == null || query.isBlank() || entries.isEmpty()) return null;
        String q = normalize(query);
        if (q.isEmpty()) return null;

        Entry exact = exactIndex.get(q);
        if (exact != null) return new Match(exact, q);

        // 查询里带修饰词：如「清炒油麦菜」「自制番茄炒蛋」——包含匹配取最长词
        for (Map.Entry<String, Entry> t : containsList) {
            String term = t.getKey();
            if (term.length() >= 2 && q.contains(term)) {
                return new Match(t.getValue(), term);
            }
        }
        // 反向：查询词是表内词的一部分，如「卤鸡腿」->「鸡腿」
        if (q.length() >= 2) {
            for (Map.Entry<String, Entry> t : containsList) {
                String term = t.getKey();
                if (term.length() >= 2 && term.length() > q.length() && term.contains(q)) {
                    return new Match(t.getValue(), t.getKey());
                }
            }
        }
        return null;
    }
}