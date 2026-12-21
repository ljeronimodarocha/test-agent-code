package com.estudo.auth.service;

import com.estudo.auth.domain.User;
import com.estudo.auth.repo.UserRepository;
import com.estudo.auth.security.TokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Teste unitario das regras de auth (Fase 11 / task 10). Cobre:
 * - normalizeRole (whitelist USER|ADMIN; role vazio/invalido cai para USER).
 * - register: email duplicado lanca; role normalizada eh persistida.
 * - login: bcrypt (novo) e fallback SHA-256 (usuarios migrados do monolito);
 *   senha errada e email desconhecido lancam.
 * - refresh: type-check (refresh renova; access rejeitado).
 * - getMe: type-check (access ok; refresh rejeitado) e usuario inexistente.
 * Mockito puro (UserRepository mockado, TokenService real), sem contexto Spring nem banco.
 */
class AuthServiceTest {

    private static final String SECRET = "segredo-de-teste-para-o-auth-service-0123456789";

    private UserRepository userRepository;
    private AuthService authService;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        authService = new AuthService(userRepository, new TokenService(SECRET));
    }

    private User user(long id, String email, String passwordHash, String role) {
        User u = new User(email, passwordHash, role);
        ReflectionTestUtils.setField(u, "id", id);
        return u;
    }

    private String sha256(String value) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    // ---- normalizeRole (via register) ----

    @Test
    void registerNormalizaRoleAdmin() {
        when(userRepository.findByEmail("ana@estudo.dev")).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            ReflectionTestUtils.setField(u, "id", 42L);
            return u;
        });

        var result = authService.register("ana@estudo.dev", "senha123", " admin ");

        assertThat(result.role()).isEqualTo("ADMIN");
    }

    @Test
    void registerRoleInvalidaCaiParaUser() {
        when(userRepository.findByEmail("bob@estudo.dev")).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            ReflectionTestUtils.setField(u, "id", 43L);
            return u;
        });

        var result = authService.register("bob@estudo.dev", "senha123", "SUPERUSER");

        assertThat(result.role()).isEqualTo("USER");
    }

    @Test
    void registerRoleVaziaCaiParaUser() {
        when(userRepository.findByEmail("carla@estudo.dev")).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            ReflectionTestUtils.setField(u, "id", 44L);
            return u;
        });

        var result = authService.register("carla@estudo.dev", "senha123", "");

        assertThat(result.role()).isEqualTo("USER");
    }

    @Test
    void registerEmailDuplicadoLanca() {
        when(userRepository.findByEmail("ana@estudo.dev"))
                .thenReturn(Optional.of(user(1L, "ana@estudo.dev", "hash", "USER")));

        assertThatThrownBy(() -> authService.register("ana@estudo.dev", "senha123", "USER"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("email ja cadastrado");
    }

    // ---- login: bcrypt + fallback SHA-256 ----

    @Test
    void loginComBcryptMatch() {
        when(userRepository.findByEmail("ana@estudo.dev"))
                .thenReturn(Optional.of(user(1L, "ana@estudo.dev", encoder.encode("senha123"), "USER")));

        var result = authService.login("ana@estudo.dev", "senha123");

        assertThat(result.userId()).isEqualTo(1L);
        assertThat(result.tokens().accessToken()).isNotBlank();
    }

    @Test
    void loginComFallbackSha256UsuariosMigrados() {
        // usuario legado do monolito (Fase 1): hash e SHA-256 hex, nao bcrypt
        when(userRepository.findByEmail("legado@estudo.dev"))
                .thenReturn(Optional.of(user(2L, "legado@estudo.dev", sha256("senha123"), "USER")));

        var result = authService.login("legado@estudo.dev", "senha123");

        assertThat(result.userId()).isEqualTo(2L);
    }

    @Test
    void loginSenhaErradaLanca() {
        when(userRepository.findByEmail("ana@estudo.dev"))
                .thenReturn(Optional.of(user(1L, "ana@estudo.dev", encoder.encode("senha123"), "USER")));

        assertThatThrownBy(() -> authService.login("ana@estudo.dev", "senha-errada"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("usuario ou senha invalidos");
    }

    @Test
    void loginEmailDesconhecidoLanca() {
        when(userRepository.findByEmail("ninguem@estudo.dev")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login("ninguem@estudo.dev", "senha123"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("usuario ou senha invalidos");
    }

    // ---- refresh: type-check ----

    @Test
    void refreshComRefreshTokenEmiteNovosTokens() {
        String refreshToken = new TokenService(SECRET).issueRefresh(1L, "ana@estudo.dev", "USER");

        var tokens = authService.refresh(refreshToken);

        assertThat(tokens.accessToken()).isNotBlank();
        assertThat(tokens.refreshToken()).isNotBlank();
    }

    @Test
    void refreshComAccessTokenRejeita() {
        // token de type=access nao serve para refresh (type-check)
        String accessToken = new TokenService(SECRET).issueAccess(1L, "ana@estudo.dev", "USER");

        assertThatThrownBy(() -> authService.refresh(accessToken))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("token nao eh de refresh");
    }

    // ---- getMe: type-check + usuario inexistente ----

    @Test
    void getMeComAccessTokenRetornaMe() {
        String accessToken = new TokenService(SECRET).issueAccess(1L, "ana@estudo.dev", "ADMIN");
        when(userRepository.findById(1L))
                .thenReturn(Optional.of(user(1L, "ana@estudo.dev", "hash", "ADMIN")));

        var me = authService.getMe(accessToken);

        assertThat(me.userId()).isEqualTo(1L);
        assertThat(me.role()).isEqualTo("ADMIN");
    }

    @Test
    void getMeComRefreshTokenRejeita() {
        String refreshToken = new TokenService(SECRET).issueRefresh(1L, "ana@estudo.dev", "USER");

        assertThatThrownBy(() -> authService.getMe(refreshToken))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("token nao eh de access");
    }

    @Test
    void getMeUsuarioNaoEncontradoLanca() {
        String accessToken = new TokenService(SECRET).issueAccess(99L, "ghost@estudo.dev", "USER");
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.getMe(accessToken))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("usuario nao encontrado");
    }
}