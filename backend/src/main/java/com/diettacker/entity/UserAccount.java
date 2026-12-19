package com.diettacker.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** 登录账号（单用户版：只允许注册一个账号） */
@Entity
@Table(name = "user_account")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class UserAccount {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String username;

    /** PBKDF2 哈希（十六进制） */
    @Column(nullable = false, length = 256)
    private String passwordHash;

    /** 盐（十六进制） */
    @Column(nullable = false, length = 128)
    private String salt;

    private LocalDateTime createdAt;
}
