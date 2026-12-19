package com.diettacker.controller;

import com.diettacker.entity.AuthToken;
import com.diettacker.entity.UserAccount;
import com.diettacker.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    private static String bearer(HttpServletRequest req) {
        String h = req.getHeader("Authorization");
        if (h != null && h.startsWith("Bearer ")) return h.substring(7).trim();
        return null;
    }

    /** 公开：账号是否已注册、当前请求是否已登录 */
    @GetMapping("/status")
    public Map<String, Object> status(HttpServletRequest req) {
        Map<String, Object> m = new HashMap<>();
        m.put("registered", authService.isRegistered());
        UserAccount u = authService.validate(bearer(req));
        m.put("authenticated", u != null);
        m.put("username", u != null ? u.getUsername() : null);
        return m;
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody Map<String, String> body) {
        try {
            AuthToken t = authService.register(body.get("username"), body.get("password"));
            Map<String, Object> m = new HashMap<>();
            m.put("token", t.getToken());
            m.put("username", body.get("username").trim());
            return ResponseEntity.ok(m);
        } catch (IllegalStateException | IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody Map<String, String> body) {
        try {
            AuthToken t = authService.login(body.get("username"), body.get("password"));
            Map<String, Object> m = new HashMap<>();
            m.put("token", t.getToken());
            m.put("username", body.get("username").trim());
            return ResponseEntity.ok(m);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/logout")
    public Map<String, Object> logout(HttpServletRequest req) {
        authService.logout(bearer(req));
        return Map.of("ok", true);
    }

    @PostMapping("/change-password")
    public ResponseEntity<?> changePassword(HttpServletRequest req, @RequestBody Map<String, String> body) {
        try {
            authService.changePassword(bearer(req), body.get("oldPassword"), body.get("newPassword"));
            return ResponseEntity.ok(Map.of("ok", true));
        } catch (IllegalStateException | IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
}
