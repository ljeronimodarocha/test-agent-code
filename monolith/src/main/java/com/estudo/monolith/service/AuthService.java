package com.estudo.monolith.service;

import com.estudo.monolith.domain.User;
import com.estudo.monolith.repo.UserRepository;
import com.estudo.monolith.security.TokenService;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** Auth do monolito: registro e login com JWT simples. Persistencia: users. */
@Service
public class AuthService {

    private final UserRepository userRepository;
    private final TokenService tokenService;

    public AuthService(UserRepository userRepository, TokenService tokenService) {
        this.userRepository = userRepository;
        this.tokenService = tokenService;
    }

    public User register(String email, String password) {
        userRepository.findByEmail(email).ifPresent(u -> {
            throw new IllegalArgumentException("email ja cadastrado: " + email);
        });
        return userRepository.save(new User(email, hash(password)));
    }

    public String login(String email, String password) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("usuario ou senha invalidos"));
        if (!user.getPasswordHash().equals(hash(password))) {
            throw new IllegalArgumentException("usuario ou senha invalidos");
        }
        return tokenService.issue(user.getId(), user.getEmail());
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