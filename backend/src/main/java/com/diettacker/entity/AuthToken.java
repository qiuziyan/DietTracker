package com.diettacker.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** 登录令牌，过期后需重新登录 */
@Entity
@Table(name = "auth_token")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AuthToken {
    @Id
    @Column(length = 128)
    private String token;

    @Column(nullable = false)
    private Long userId;

    @Column(nullable = false)
    private LocalDateTime expiresAt;
}
