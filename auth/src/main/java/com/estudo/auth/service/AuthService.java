package com.estudo.auth.service;

import com.estudo.auth.domain.User;
import com.estudo.auth.repo.UserRepository;
import com.estudo.auth.security.TokenService;
import io.jsonwebtoken.Claims;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;

/** Regras de auth do auth-service: registro/login/refresh/getMe (bcrypt + JWT). */
@Service
public class AuthService {

    private final UserRepository userRepository;
    private final TokenService tokenService;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public AuthService(UserRepository userRepository, TokenService tokenService) {
        this.userRepository = userRepository;
        this.tokenService = tokenService;
    }

    public record Tokens(String accessToken, String refreshToken) {
    }

    public record AuthResult(long userId, String email, String role, Tokens tokens) {
    }

    public AuthResult register(String email, String password, String role) {
        userRepository.findByEmail(email).ifPresent(u -> {
            throw new IllegalArgumentException("email ja cadastrado: " + email);
        });
        String effectiveRole = normalizeRole(role);
        User user = userRepository.save(new User(email, passwordEncoder.encode(password), effectiveRole));
        return new AuthResult(user.getId(), user.getEmail(), user.getRole(), issueTokens(user));
    }

    /**
     * Whitelist de roles (Fase 11 / task 08): apenas USER|ADMIN; role vazio/invalido
     * cai para USER. Evita que um chamador gRPC direto (porta 9090) se auto-declare
     * com roles arbitrarios. Observacao: um chamador direto ainda pode se auto-declarar
     * ADMIN (inerente ao registro sem gateway); o gateway define o role via auth.
     */
    private static String normalizeRole(String role) {
        if (role == null || role.isBlank()) {
            return "USER";
        }
        String normalized = role.trim().toUpperCase(java.util.Locale.ROOT);
        return "USER".equals(normalized) || "ADMIN".equals(normalized) ? normalized : "USER";
    }

    public AuthResult login(String email, String password) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("usuario ou senha invalidos"));
        if (!matchesPassword(password, user.getPasswordHash())) {
            throw new IllegalArgumentException("usuario ou senha invalidos");
        }
        return new AuthResult(user.getId(), user.getEmail(), user.getRole(), issueTokens(user));
    }

    /**
     * Verificacao transitional: bcrypt (novo) com fallback para SHA-256 (hash legado
     * dos usuarios migrados do monolito na Fase 1). Sem o fallback, os usuarios
     * migrados nao conseguiriam logar apos a extracao.
     */
    private boolean matchesPassword(String raw, String storedHash) {
        if (passwordEncoder.matches(raw, storedHash)) {
            return true;
        }
        return sha256(raw).equals(storedHash);
    }

    private String sha256(String value) {
        try {
            var digest = java.security.MessageDigest.getInstance("SHA-256");
            return java.util.HexFormat.of()
                    .formatHex(digest.digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public Tokens refresh(String refreshToken) {
        Claims claims = tokenService.verify(refreshToken);
        if (!"refresh".equals(claims.get("type", String.class))) {
            throw new IllegalArgumentException("token nao eh de refresh");
        }
        long userId = Long.parseLong(claims.getSubject());
        String email = claims.get("email", String.class);
        String role = claims.get("role", String.class);
        return new Tokens(tokenService.issueAccess(userId, email, role),
                tokenService.issueRefresh(userId, email, role));
    }

    public record Me(long userId, String email, String role) {
    }

    public Me getMe(String accessToken) {
        Claims claims = tokenService.verify(accessToken);
        if (!"access".equals(claims.get("type", String.class))) {
            throw new IllegalArgumentException("token nao eh de access");
        }
        long userId = Long.parseLong(claims.getSubject());
        return userRepository.findById(userId)
                .map(u -> new Me(u.getId(), u.getEmail(), u.getRole()))
                .orElseThrow(() -> new IllegalArgumentException("usuario nao encontrado"));
    }

    public record UserSummary(long id, String email, String role) {
    }

    /** Listagem de usuarios para a area admin (Fase 9 / task 01). */
    public List<UserSummary> listUsers() {
        return userRepository.findAll().stream()
                .map(u -> new UserSummary(u.getId(), u.getEmail(), u.getRole()))
                .toList();
    }

    private Tokens issueTokens(User user) {
        return new Tokens(
                tokenService.issueAccess(user.getId(), user.getEmail(), user.getRole()),
                tokenService.issueRefresh(user.getId(), user.getEmail(), user.getRole()));
    }
}