package com.estudo.monolith.web;

import com.estudo.monolith.service.AuthService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Auth do monolito: registro/login delegados ao auth-service via gRPC (Fase 2 / Task 01).
 */
@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    public record RegisterRequest(String email, String password) {
    }

    public record LoginRequest(String email, String password) {
    }

    @PostMapping("/register")
    public Map<String, Object> register(@RequestBody RegisterRequest request) {
        return toMap(authService.register(request.email(), request.password()));
    }

    @PostMapping("/login")
    public Map<String, Object> login(@RequestBody LoginRequest request) {
        return toMap(authService.login(request.email(), request.password()));
    }

    private Map<String, Object> toMap(AuthService.AuthResult result) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("userId", result.userId());
        map.put("email", result.email());
        map.put("role", result.role());
        map.put("accessToken", result.accessToken());
        map.put("refreshToken", result.refreshToken());
        return map;
    }
}