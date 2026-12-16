package com.estudo.monolith.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Auth simples do monolito: valida o Bearer token nas rotas protegidas
 * (/cart/**, /orders/**) e injeta o userId como atributo da request.
 * Na Fase 4 isso vira gateway + propagacao de metadata gRPC.
 */
@Component
public class AuthFilter extends OncePerRequestFilter {

    private static final List<String> PROTECTED_PREFIXES = List.of("/cart", "/orders", "/notifications");

    private final TokenService tokenService;

    public AuthFilter(TokenService tokenService) {
        this.tokenService = tokenService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        boolean protectedPath = PROTECTED_PREFIXES.stream().anyMatch(path::startsWith);

        if (!protectedPath) {
            chain.doFilter(request, response);
            return;
        }

        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json");
            response.getWriter().write("{\"error\":\"Authorization Bearer obrigatorio\"}");
            return;
        }

        try {
            long userId = tokenService.verifyUserId(header.substring(7));
            request.setAttribute("userId", userId);
        } catch (Exception e) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json");
            response.getWriter().write("{\"error\":\"token invalido ou expirado\"}");
            return;
        }
        // Fora do try: erros do controller nao sao confundidos com token invalido.
        chain.doFilter(request, response);
    }
}