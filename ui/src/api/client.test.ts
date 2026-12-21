import { describe, it, expect, vi, beforeEach } from "vitest";

/**
 * Teste unitario do single-flight de refresh (Fase 11 / task 07 — integra com
 * a task 13, que monta a infra de vitest/ESLint na UI). Cobre os dois pontos da
 * correcao de sessao:
 * 1. Chamadas concorrentes com 401 compartilham UMA promise de refresh — um
 *    unico fetch a /auth/refresh (single-flight de client.ts:64-91).
 * 2. Refresh falho (401 duplo) limpa os tokens e avisa os ouvintes de
 *    subscribeUnauthorized — a sessao derruba de verdade (task 07).
 *
 * Mocka `fetch` com o Response global do Node. Sem localStorage (ambiente node)
 * os tokens ficam so em memoria — setTokens atribui `tokens` antes do try/catch
 * do localStorage, entao o estado em memoria funciona. vi.resetModules() da uma
 * instancia fresca do modulo por teste (tokens/refreshPromise zerados).
 */

function json(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" }
  });
}

describe("client — refresh single-flight e queda de sessao", () => {
  beforeEach(() => {
    vi.resetModules();
  });

  it("duas chamadas concorrentes com 401 disparam UM refresh", async () => {
    const { apiCall, setTokens } = await import("./client");
    setTokens({ accessToken: "expired", refreshToken: "r1" });

    let refreshCalls = 0;
    vi.stubGlobal(
      "fetch",
      vi.fn(async (url: string) => {
        if (String(url).endsWith("/auth/refresh")) {
          refreshCalls++;
          return json({ accessToken: "new", refreshToken: "r2" });
        }
        return json({ error: "unauthorized" }, 401);
      })
    );

    const results = await Promise.allSettled([
      apiCall("GET", "/cart"),
      apiCall("GET", "/orders")
    ]);

    // O retry tambem devolve 401 no mock, entao ambas rejeitam — mas o refresh
    // e compartilhado (single-flight): UM unico fetch a /auth/refresh.
    expect(results.every((r) => r.status === "rejected")).toBe(true);
    expect(refreshCalls).toBe(1);
  });

  it("refresh falho limpa os tokens e avisa os ouvintes", async () => {
    const { apiCall, setTokens, getTokens, subscribeUnauthorized } = await import("./client");
    setTokens({ accessToken: "expired", refreshToken: "r1" });

    let notified = 0;
    const unsubscribe = subscribeUnauthorized(() => {
      notified++;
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

    await apiCall("GET", "/cart").catch(() => undefined);

    expect(getTokens()).toBeNull(); // tokens limpos (401 duplo)
    expect(notified).toBe(1);       // ouvinte avisado — sessao derrubada
    unsubscribe();
  });
});