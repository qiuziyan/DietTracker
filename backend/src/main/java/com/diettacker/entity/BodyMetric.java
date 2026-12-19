package com.diettacker.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;

@Entity
@Table(name = "body_metric")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class BodyMetric {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 记录日期 */
    @Column(unique = true)
    private LocalDate date;

    /** 体重 kg */
    private Double weight;

    /** 腰围 cm */
    private Double waist;

    /** 胸围 cm */
    private Double chest;

    /** 臀围 cm */
    private Double hip;

    /** 臂围 cm */
    private Double arm;

    /** 大腿围 cm */
    private Double thigh;

    /** 小腿围 cm */
    private Double calf;

    /** 备注 */
    private String note;
}
