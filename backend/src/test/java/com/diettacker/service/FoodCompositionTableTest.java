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

    @Test
    void skinlessAndSkinOnChickenThighAreDistinct() {
        FoodCompositionTable.Match skinless = table.match("去皮鸡腿肉");
        assertNotNull(skinless);
        assertEquals("去皮鸡腿肉", skinless.entry.name);
        assertEquals(121, skinless.entry.kcal, 0.01);
        assertEquals(19.7, skinless.entry.protein, 0.01);
        assertEquals(4.5, skinless.entry.fat, 0.01);

        FoodCompositionTable.Match skinOn = table.match("鸡腿肉");
        assertNotNull(skinOn);
        assertEquals("带皮鸡腿", skinOn.entry.name);
        assertEquals(181, skinOn.entry.kcal, 0.01);
        assertEquals(13.0, skinOn.entry.fat, 0.01);

        assertEquals("去皮鸡腿肉", table.match("去皮鸡腿").entry.name);
        assertEquals("带皮鸡腿", table.match("卤鸡腿").entry.name);
        assertEquals("带皮鸡腿", table.match("鸡腿（带皮）").entry.name);
    }

    @Test
    void combinedNamePrefersSkinlessWhenNameSaysSkinless() {
        // 模型 food 写成泛称「鸡腿肉」，但 name 明确写了「去皮鸡腿肉」时，应命中去皮条目
        FoodCompositionTable.Match m = table.match("鸡腿肉 去皮鸡腿肉");
        assertNotNull(m);
        assertEquals("去皮鸡腿肉", m.entry.name);
    }
}