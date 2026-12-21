// Cliente de API (Fase 9 / task 02): wrapper de fetch com base relativa /api
// (o nginx em produção e o proxy do Vite em dev removem o prefixo e encaminham
// ao gateway). Injeta o Bearer token; em 401 tenta UM refresh (single-flight —
// chamadas concorrentes compartilham a mesma Promise de refresh) e refaz a
// chamada uma vez; se o refresh falhar, desloga.
//
// D-020 / ADR-013: renovação automática via POST /auth/refresh (rota nova do
// gateway chamando o RPC Refresh do auth-service).

const BASE = "/api";

export interface Tokens {
  accessToken: string;
  refreshToken: string;
}

let tokens: Tokens | null = readStoredTokens();
let refreshPromise: Promise<Tokens | null> | null = null;

function readStoredTokens(): Tokens | null {
  try {
    const accessToken = localStorage.getItem("accessToken");
    const refreshToken = localStorage.getItem("refreshToken");
    if (accessToken && refreshToken) {
      return { accessToken, refreshToken };
    }
  } catch {
    // localStorage indisponível (ex.: SSR/teste) — tokens ficam só em memória.
  }
  return null;
}

export function setTokens(next: Tokens | null): void {
  tokens = next;
  try {
    if (next) {
      localStorage.setItem("accessToken", next.accessToken);
      localStorage.setItem("refreshToken", next.refreshToken);
    } else {
      localStorage.removeItem("accessToken");
      localStorage.removeItem("refreshToken");
    }
  } catch {
    // sem persistência — ok para o estudo.
  }
}

export function getTokens(): Tokens | null {
  return tokens;
}

// --- Sessao: aviso de 401 sem refresh (Fase 11 / task 07) -------------------
// Antes, `onUnauthorized` era codigo morto (nenhum chamador passava callback):
// quando o refresh falhava (401 duplo), os tokens eram limpos mas o estado
// `user` do AuthContext persistia e os guards seguiam exibindo a UI
// "autenticada" sem tokens. Aqui mantemos uma lista de ouvintes; o AuthContext
// assina e derruba a sessao de verdade (setUser(null)).
type UnauthorizedListener = () => void;
const unauthorizedListeners = new Set<UnauthorizedListener>();

/** Regista um callback chamado quando o refresh falha; devolve o unsubscribe. */
export function subscribeUnauthorized(listener: UnauthorizedListener): () => void {
  unauthorizedListeners.add(listener);
  return () => {
    unauthorizedListeners.delete(listener);
  };
}

function notifyUnauthorized(): void {
  unauthorizedListeners.forEach((listener) => listener());
}

/** Decodifica claims do JWT sem biblioteca (payload base64url). Faz o padding
 *  de base64 ANTES do atob (Fase 11 / task 07): payloads sem multiplo de 4
 *  caem no catch e perdiam a sessao silenciosamente — hoje sem padding. O
 *  padding correto e (4 - len % 4) % 4 (0, 2 ou 1 chars de "="). */
export function decodeClaims(token: string): Record<string, unknown> | null {
  try {
    const payload = token.split(".")[1];
    const normalized = payload.replace(/-/g, "+").replace(/_/g, "/");
    const padded = normalized + "=".repeat((4 - (normalized.length % 4)) % 4);
    const json = atob(padded);
    return JSON.parse(json);
  } catch {
    return null;
  }
}

/** Renova os tokens via POST /auth/refresh (single-flight). */
async function refreshTokens(): Promise<Tokens | null> {
  if (!tokens) {
    return null;
  }
  if (!refreshPromise) {
    refreshPromise = (async () => {
      try {
        const response = await fetch(`${BASE}/auth/refresh`, {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({ refresh_token: tokens?.refreshToken }),
        });
        if (!response.ok) {
          return null;
        }
        const body = (await response.json()) as Tokens;
        const next = { accessToken: body.accessToken, refreshToken: body.refreshToken };
        setTokens(next);
        return next;
      } catch {
        return null;
      } finally {
        refreshPromise = null;
      }
    })();
  }
  return refreshPromise;
}

export class ApiError extends Error {
  readonly status: number;

  constructor(status: number, message: string) {
    super(message);
    this.status = status;
  }
}

async function parseError(response: Response): Promise<ApiError> {
  let message = `erro ${response.status}`;
  try {
    const body = (await response.json()) as { error?: string; message?: string };
    message = body.error ?? body.message ?? message;
  } catch {
    // corpo não-JSON — mantém a mensagem default.
  }
  return new ApiError(response.status, message);
}

/**
 * Chamada API: method + path (relativo à base /api) + body opcional.
 * Em 401: renova (uma vez) e refaz; falhas do refresh deslogam e propagam 401.
 */
export async function apiCall<T>(
  method: string,
  path: string,
  body?: unknown,
  onUnauthorized?: () => void
): Promise<T> {
  const doFetch = async (accessToken: string | null): Promise<Response> => {
    const headers: Record<string, string> = {};
    if (accessToken) {
      headers["Authorization"] = `Bearer ${accessToken}`;
    }
    if (body !== undefined) {
      headers["Content-Type"] = "application/json";
    }
    return fetch(`${BASE}${path}`, {
      method,
      headers,
      body: body !== undefined ? JSON.stringify(body) : undefined,
    });
  };

  let response = await doFetch(tokens?.accessToken ?? null);
  if (response.status === 401) {
    const refreshed = await refreshTokens();
    if (!refreshed) {
      setTokens(null);
      notifyUnauthorized(); // derruba a sessao de verdade (task 07)
      onUnauthorized?.();
      throw await parseError(response);
    }
    response = await doFetch(refreshed.accessToken);
  }
  if (!response.ok) {
    throw await parseError(response);
  }
  if (response.status === 204 || response.headers.get("content-length") === "0") {
    return undefined as T;
  }
  const text = await response.text();
  return text ? (JSON.parse(text) as T) : (undefined as T);
}