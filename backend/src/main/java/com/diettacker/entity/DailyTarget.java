package com.diettacker.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;

@Entity
@Table(name = "daily_target")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class DailyTarget {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 目标日期 */
    @Column(unique = true)
    private LocalDate date;

    /** 目标热量 kcal */
    private Double calories;

    /** 蛋白质 g */
    private Double protein;

    /** 脂肪 g */
    private Double fat;

    /** 碳水 g */
    private Double carbs;

    /** 膳食纤维 g */
    private Double fiber;
}
