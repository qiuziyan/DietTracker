package com.diettacker.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FoodCompositionTableTest {

    private FoodCompositionTable table;

    @BeforeEach
    void setUp() {
        table = new FoodCompositionTable();
        table.load();
    }

    private FoodCompositionTable.Match assertMatch(String query, String expectedName) {
        FoodCompositionTable.Match m = table.match(query);
        assertNotNull(m, "未匹配: " + query);
        assertEquals(expectedName, m.entry.name, "查询: " + query);
        return m;
    }

    @Test
    void chickenStatesAreDistinct() {
        FoodCompositionTable.Match skinlessRaw = assertMatch("去皮鸡腿肉", "生去皮鸡腿肉");
        assertEquals(121, skinlessRaw.entry.kcal, 0.01);
        assertEquals(19.7, skinlessRaw.entry.protein, 0.01);
        assertEquals(4.5, skinlessRaw.entry.fat, 0.01);

        assertMatch("鸡腿肉", "生带皮鸡腿");
        assertMatch("带皮鸡腿", "生带皮鸡腿");
        assertMatch("生带皮鸡腿", "生带皮鸡腿");
        assertMatch("去皮鸡腿", "生去皮鸡腿肉");
        assertMatch("鸡腿（带皮）", "生带皮鸡腿");

        assertMatch("生鸡肉", "生鸡肉（带皮）");
        assertMatch("熟鸡肉", "熟鸡肉（带皮）");
        assertMatch("去皮熟鸡肉", "熟去皮鸡肉");
        assertMatch("熟去皮鸡肉", "熟去皮鸡肉");
        assertMatch("熟去皮鸡腿肉", "熟去皮鸡腿肉");
        assertMatch("熟去皮鸡胸肉", "熟鸡胸肉（去皮）");
        assertMatch("生鸡胸肉", "生鸡胸肉（去皮）");
    }

    @Test
    void otherCategoriesDistinguishStates() {
        assertMatch("生鸡蛋", "生鸡蛋");
        assertMatch("水煮蛋", "水煮蛋");
        assertMatch("鸡蛋", "生鸡蛋");

        assertMatch("全脂牛奶", "牛奶");
        assertMatch("脱脂牛奶", "脱脂牛奶");
        assertMatch("低脂牛奶", "低脂牛奶");

        assertMatch("生大米", "生大米");
        assertMatch("米饭", "米饭");
        assertMatch("面条", "煮面条");
        assertMatch("米粉", "煮米粉");

        assertMatch("生瘦猪肉", "生瘦猪肉");
        assertMatch("瘦肉", "生瘦猪肉");
        assertMatch("五花肉", "五花肉");
        assertMatch("生瘦牛肉", "生瘦牛肉");
        assertMatch("牛腱", "牛腱子");

        assertMatch("豆浆", "豆浆");
        assertMatch("甜豆浆", "甜豆浆");
    }

    @Test
    void conflictingQualifiersDoNotMapToWrongState() {
        FoodCompositionTable.Match m = table.match("肥猪肉");
        assertTrue(m == null || !"生瘦猪肉".equals(m.entry.name), "肥猪肉不应配到瘦猪肉");
        FoodCompositionTable.Match cookedLeg = table.match("熟鸡腿肉");
        assertTrue(cookedLeg == null || !"生带皮鸡腿".equals(cookedLeg.entry.name), "熟鸡腿肉不应配到生带皮鸡腿");
    }

    @Test
    void combinedNamePrefersSkinlessWhenNameSaysSkinless() {
        // 模型 food 写成泛称「鸡腿肉」，但 name 明确写了「去皮鸡腿肉」时，应命中去皮条目
        FoodCompositionTable.Match m = table.match("鸡腿肉 去皮鸡腿肉");
        assertNotNull(m);
        assertEquals("生去皮鸡腿肉", m.entry.name);
    }
}