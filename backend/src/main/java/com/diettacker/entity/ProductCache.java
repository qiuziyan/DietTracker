package com.diettacker.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * 扫码商品缓存：条码 / 二维码内容 → 商品营养（每 100 克 / 毫升）。
 * 扫码查到商品信息后写入；查不到时用户拍营养成分表识别成功后也会「记住」条码，下次直接命中。
 */
@Entity
@Table(name = "product_cache")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ProductCache {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 条码数字或二维码原文（唯一） */
    @Column(unique = true, length = 2048)
    private String code;

    /** 类型：barcode / qr / text */
    private String codeType;

    /** 商品名（含品牌） */
    private String name;

    /** 来源：OpenFoodFacts / 二维码解析 / 营养成分表识别 */
    private String source;

    /** 以下均为每 100 克（毫升）的营养值 */
    private Double calories;
    private Double protein;
    private Double fat;
    private Double carbs;
    private Double fiber;

    private LocalDateTime createdAt;
}