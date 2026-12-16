package com.estudo.monolith.repo;

import com.estudo.monolith.domain.User;
import org.springframework.stereotype.Repository;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/** Repositorio em memoria de usuarios (trocar por JPA na task 02). */
@Repository
public class UserRepo {

    private final Map<Long, User> users = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong(1);

    public User save(String email, String passwordHash) {
        User user = new User(sequence.getAndIncrement(), email, passwordHash);
        users.put(user.id(), user);
        return user;
    }

    public Optional<User> findByEmail(String email) {
        return users.values().stream().filter(u -> u.email().equalsIgnoreCase(email)).findFirst();
    }

    public Optional<User> findById(long id) {
        return Optional.ofNullable(users.get(id));
    }
}