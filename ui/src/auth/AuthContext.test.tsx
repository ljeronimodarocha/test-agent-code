// @vitest-environment jsdom
import { describe, it, expect, vi, beforeEach, afterEach } from "vitest";
import { render, screen, act, cleanup } from "@testing-library/react";
import type { ReactNode } from "react";

/**
 * Teste unitario do AuthContext (Fase 11 / task 13 — integra com task 07).
 * Cobre a "sessao de verdade" da correcao de task 07:
 * 1. Restauracao: o lazy init do AuthProvider le os tokens armazenados e o
 *    guard ve a user (isAuthenticated/isAdmin correctos a partir do JWT).
 * 2. Queda: quando o refresh falha (401 duplo), o client avisa via
 *    subscribeUnauthorized e o AuthContext faz setUser(null) — os guards
 *    re-renderizam para a sessao derrubada em vez de exibirem a UI autenticada.
 *
 * Mocka `fetch` (Response global). jsdom da localStorage/atob/btoa.
 * vi.resetModules() da instancia fresca do modulo client por teste; AuthProvider
 * e useAuth sao importados DINAMICAMENTE no MESMO teste para compartilhar a
 * instancia de contexto (Provider e consumer do mesmo modulo).
 */

function json(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" }
  });
}

/** JWT fake (header.payload.sig) — decodeClaims faz o parsing do payload. */
function fakeJwt(claims: Record<string, unknown>): string {
  const payload = btoa(JSON.stringify(claims));
  return `eyJhbGciOiJub25lIn0.${payload}.sig`;
}

describe("AuthContext — sessao restaurada e derrubada (task 07)", () => {
  beforeEach(() => {
    vi.resetModules();
    // localStorage nao e exposto neste ambiente (vitest+jsdom); limpa se
    // disponivel — os tokens ficam em memoria (setTokens atribui antes do
    // try/catch do client.ts), entao a limpeza e apenas higienica.
    if (typeof localStorage !== "undefined") {
      localStorage.clear();
    }
  });

  afterEach(() => {
    cleanup();
    vi.unstubAllGlobals();
  });

  it("restaura a sessao do token armazenado (lazy init)", async () => {
    const client = await import("../api/client");
    const { AuthProvider, useAuth } = await import("./AuthContext");
    client.setTokens({
      accessToken: fakeJwt({ sub: "1", role: "ADMIN", email: "admin@estudo.com" }),
      refreshToken: "r1"
    });

    function Probe(): ReactNode {
      const { user, isAuthenticated, isAdmin } = useAuth();
      return (
        <div>
          <span data-testid="auth">{String(isAuthenticated)}</span>
          <span data-testid="admin">{String(isAdmin)}</span>
          <span data-testid="user">{user ? user.email : "null"}</span>
        </div>
      );
    }

    render(
      <AuthProvider>
        <Probe />
      </AuthProvider>
    );

    expect(screen.getByTestId("auth").textContent).toBe("true");
    expect(screen.getByTestId("admin").textContent).toBe("true");
    expect(screen.getByTestId("user").textContent).toBe("admin@estudo.com");
  });

  it("refresh falho derruba a sessao (subscribeUnauthorized -> setUser(null))", async () => {
    const client = await import("../api/client");
    const { AuthProvider, useAuth } = await import("./AuthContext");
    client.setTokens({
      accessToken: fakeJwt({ sub: "1", role: "USER", email: "user@estudo.com" }),
      refreshToken: "r1"
    });

    vi.stubGlobal(
      "fetch",
      vi.fn(async (url: string) => {
        if (String(url).endsWith("/auth/refresh")) {
          return json({ error: "refresh invalido" }, 401); // refresh falha
        }
        return json({ error: "unauthorized" }, 401);
      })
    );

    function Probe(): ReactNode {
      const { user, isAuthenticated } = useAuth();
      return (
        <div>
          <span data-testid="auth">{String(isAuthenticated)}</span>
          <span data-testid="user">{user ? user.email : "null"}</span>
        </div>
      );
    }

    render(
      <AuthProvider>
        <Probe />
      </AuthProvider>
    );
    // Sessao restaurada antes do evento de unauthorized.
    expect(screen.getByTestId("auth").textContent).toBe("true");

    // apiCall -> 401 -> refresh falha -> notifyUnauthorized -> setUser(null).
    // (apiCall rejeita; a queda vem do ouvinte, nao do retorno.)
    await act(async () => {
      await client.apiCall("GET", "/cart").catch(() => undefined);
    });

    expect(screen.getByTestId("auth").textContent).toBe("false");
    expect(screen.getByTestId("user").textContent).toBe("null");
  });
});
