package com.estudo.monolith.service;

import com.estudo.monolith.domain.User;
import com.estudo.monolith.repo.UserRepo;
import com.estudo.monolith.security.TokenService;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** Auth do monolito: registro e login com JWT simples. */
@Service
public class AuthService {

    private final UserRepo userRepo;
    private final TokenService tokenService;

    public AuthService(UserRepo userRepo, TokenService tokenService) {
        this.userRepo = userRepo;
        this.tokenService = tokenService;
    }

    public User register(String email, String password) {
        userRepo.findByEmail(email).ifPresent(u -> {
            throw new IllegalArgumentException("email ja cadastrado: " + email);
        });
        return userRepo.save(email, hash(password));
    }

    public String login(String email, String password) {
        User user = userRepo.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("usuario ou senha invalidos"));
        if (!user.passwordHash().equals(hash(password))) {
            throw new IllegalArgumentException("usuario ou senha invalidos");
        }
        return tokenService.issue(user.id(), user.email());
    }

    private String hash(String password) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(password.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}