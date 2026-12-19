package com.diettacker.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "user_profile")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class UserProfile {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 性别：男 / 女 */
    private String gender;

    /** 出生日期，用于计算年龄 */
    private LocalDate birthDate;

    /** 身高 cm */
    private Double heightCm;

    /** 当前体重 kg */
    private Double weightKg;

    /** 活动水平：sedentary / light / moderate / active */
    private String activityLevel;

    private LocalDateTime updatedAt;
}
