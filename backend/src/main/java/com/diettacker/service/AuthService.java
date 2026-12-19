package com.diettacker.service;

import com.diettacker.entity.AuthToken;
import com.diettacker.entity.UserAccount;
import com.diettacker.repository.AuthTokenRepository;
import com.diettacker.repository.UserAccountRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.HexFormat;

/**
 * 单用户登录：只允许注册一个账号，注册后关闭注册入口。
 * 口令使用 PBKDF2-HMAC-SHA256 加盐哈希存储；登录后签发随机令牌（有效期 30 天）。
 */
@Service
public class AuthService {
    private static final int ITERATIONS = 60000;
    private static final int KEY_BITS = 256;
    private static final int TOKEN_DAYS = 30;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserAccountRepository accountRepo;
    private final AuthTokenRepository tokenRepo;

    public AuthService(UserAccountRepository accountRepo, AuthTokenRepository tokenRepo) {
        this.accountRepo = accountRepo;
        this.tokenRepo = tokenRepo;
    }

    public boolean isRegistered() {
        return accountRepo.count() > 0;
    }

    @Transactional
    public AuthToken register(String username, String password) {
        if (isRegistered()) {
            throw new IllegalStateException("已存在账号，单用户版不支持重复注册");
        }
        String u = username == null ? "" : username.trim();
        if (u.length() < 2 || u.length() > 32) {
            throw new IllegalArgumentException("用户名长度需为 2–32 个字符");
        }
        if (password == null || password.length() < 6) {
            throw new IllegalArgumentException("密码至少 6 位");
        }
        String salt = randomHex(16);
        UserAccount acc = new UserAccount();
        acc.setUsername(u);
        acc.setSalt(salt);
        acc.setPasswordHash(hash(password, salt));
        acc.setCreatedAt(LocalDateTime.now());
        acc = accountRepo.save(acc);
        return issueToken(acc.getId());
    }

    @Transactional
    public AuthToken login(String username, String password) {
        String u = username == null ? "" : username.trim();
        UserAccount acc = accountRepo.findByUsername(u)
                .orElseThrow(() -> new IllegalArgumentException("用户名或密码错误"));
        String hash = hash(password == null ? "" : password, acc.getSalt());
        if (!MessageDigest.isEqual(hash.getBytes(), acc.getPasswordHash().getBytes())) {
            throw new IllegalArgumentException("用户名或密码错误");
        }
        return issueToken(acc.getId());
    }

    public UserAccount validate(String token) {
        if (token == null || token.isBlank()) return null;
        AuthToken t = tokenRepo.findById(token).orElse(null);
        if (t == null) return null;
        if (t.getExpiresAt().isBefore(LocalDateTime.now())) {
            tokenRepo.deleteById(token);
            return null;
        }
        return accountRepo.findById(t.getUserId()).orElse(null);
    }

    @Transactional
    public void logout(String token) {
        if (token != null && !token.isBlank()) tokenRepo.deleteById(token);
    }

    @Transactional
    public void changePassword(String token, String oldPassword, String newPassword) {
        UserAccount acc = validate(token);
        if (acc == null) throw new IllegalStateException("未登录");
        String oldHash = hash(oldPassword == null ? "" : oldPassword, acc.getSalt());
        if (!MessageDigest.isEqual(oldHash.getBytes(), acc.getPasswordHash().getBytes())) {
            throw new IllegalArgumentException("原密码不正确");
        }
        if (newPassword == null || newPassword.length() < 6) {
            throw new IllegalArgumentException("新密码至少 6 位");
        }
        String salt = randomHex(16);
        acc.setSalt(salt);
        acc.setPasswordHash(hash(newPassword, salt));
        accountRepo.save(acc);
        // 修改密码后使所有旧令牌失效
        tokenRepo.deleteByUserId(acc.getId());
    }

    public UserAccount currentUser(String token) {
        return validate(token);
    }

    private AuthToken issueToken(Long userId) {
        tokenRepo.deleteByExpiresAtBefore(LocalDateTime.now());
        AuthToken t = new AuthToken();
        t.setToken(randomHex(32));
        t.setUserId(userId);
        t.setExpiresAt(LocalDateTime.now().plusDays(TOKEN_DAYS));
        return tokenRepo.save(t);
    }

    private static String randomHex(int bytes) {
        byte[] b = new byte[bytes];
        RANDOM.nextBytes(b);
        return HexFormat.of().formatHex(b);
    }

    private static String hash(String password, String saltHex) {
        try {
            PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), HexFormat.of().parseHex(saltHex), ITERATIONS, KEY_BITS);
            SecretKeyFactory f = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            return HexFormat.of().formatHex(f.generateSecret(spec).getEncoded());
        } catch (Exception e) {
            throw new RuntimeException("密码哈希失败", e);
        }
    }
}
