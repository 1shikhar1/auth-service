package com.concept.authservice.controller;

import com.concept.authservice.model.SignupRequest;
import com.concept.authservice.model.User;
import com.concept.authservice.util.JwtUtil;
import com.concept.authservice.service.UserService;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserService userService;
    private final JwtUtil jwtUtil;
    private final RedisTemplate<String, String> redisTemplate;

    public AuthController(UserService userService, JwtUtil jwtUtil, RedisTemplate<String, String> redisTemplate) {
        this.userService = userService;
        this.jwtUtil = jwtUtil;
        this.redisTemplate = redisTemplate;
    }

    // ---------------- Signup ----------------
    @PostMapping("/signup")
    public ResponseEntity<?> signup(@RequestBody SignupRequest request) throws Exception {
        if (userService.getUserByEmail(request.getEmail()).isPresent()) {
            return ResponseEntity.badRequest().body("User with this email already exists");
        }

        String salt = generateSalt();
        String hashedPassword = hashPassword(request.getPassword(), salt);

        User newUser = new User(request.getEmail(), hashedPassword + ":" + salt);
        userService.createUser(newUser);

        return ResponseEntity.ok("User registered successfully");
    }

    // ---------------- Login ----------------
    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestParam String email, @RequestParam String password) throws Exception {
        User user = userService.getUserByEmail(email)
                .orElseThrow(() -> new RuntimeException("Invalid email or password"));

        String[] parts = user.getPasswordHash().split(":");
        String storedHash = parts[0];
        String salt = parts[1];

        if (!storedHash.equals(hashPassword(password, salt))) {
            return ResponseEntity.status(401).body("Invalid email or password");
        }

        String accessToken = jwtUtil.generateAccessToken(user.getId(), user.getEmail());
        String refreshToken = jwtUtil.generateRefreshToken(user.getId());

        redisTemplate.opsForValue().set("refresh:" + user.getId(), refreshToken, 5, TimeUnit.MINUTES);

        return ResponseEntity.ok(new AuthResponse(accessToken, refreshToken));
    }

    // ---------------- Logout ----------------
    @PostMapping("/logout")
    public ResponseEntity<?> logout(@RequestParam UUID userId) {
        redisTemplate.delete("refresh:" + userId);
        return ResponseEntity.ok("Logged out successfully");
    }

    // ---------------- Refresh Token ----------------
    @PostMapping("/refresh")
    public ResponseEntity<?> refresh(@RequestParam UUID userId, @RequestParam String refreshToken) {
        String storedToken = redisTemplate.opsForValue().get("refresh:" + userId);
        if (storedToken == null || !storedToken.equals(refreshToken) || !jwtUtil.validateToken(refreshToken)) {
            return ResponseEntity.status(401).body("Invalid refresh token");
        }

        User user = userService.getUserById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        String newAccessToken = jwtUtil.generateAccessToken(userId, user.getEmail());
        return ResponseEntity.ok(new AccessTokenResponse(newAccessToken));
    }

    // ---------------- Password Reset ----------------
    @PostMapping("/reset-password")
    public ResponseEntity<?> resetPassword(@RequestParam String email, @RequestParam String newPassword) throws Exception {
        User user = userService.getUserByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        String salt = generateSalt();
        String hashedPassword = hashPassword(newPassword, salt);
        user.setPasswordHash(hashedPassword + ":" + salt);
        userService.createUser(user); // Save updated user

        return ResponseEntity.ok("Password updated successfully");
    }

    // ---------------- Password Hashing Utils ----------------
    private String generateSalt() {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        return Base64.getEncoder().encodeToString(salt);
    }

    private String hashPassword(String password, String salt) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        md.update(salt.getBytes(StandardCharsets.UTF_8));
        byte[] hashed = md.digest(password.getBytes(StandardCharsets.UTF_8));
        return Base64.getEncoder().encodeToString(hashed);
    }

    // ---------------- Response DTOs ----------------
    static class AuthResponse {
        private String accessToken;
        private String refreshToken;
        public AuthResponse(String accessToken, String refreshToken) {
            this.accessToken = accessToken;
            this.refreshToken = refreshToken;
        }
        public String getAccessToken() { return accessToken; }
        public String getRefreshToken() { return refreshToken; }
    }

    static class AccessTokenResponse {
        private String accessToken;
        public AccessTokenResponse(String accessToken) { this.accessToken = accessToken; }
        public String getAccessToken() { return accessToken; }
    }
}