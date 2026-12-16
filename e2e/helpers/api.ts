import { APIRequestContext, request, expect } from '@playwright/test';

/**
 * Helpers de REST (Fase 8 / Task 01): APIRequestContext apontando para o
 * gateway (borda REST única, porta 8088). Sem browser — API-only (D-011).
 *
 * Superfície REST (GatewayConfig): /auth/register, /auth/login, /products,
 * /cart, /orders/checkout, /orders, /orders/{id}, /notifications.
 */

/** Base URL do gateway (port-forward do cluster kind `estudo`, D-011). */
export const BASE_URL = process.env.E2E_BASE_URL ?? 'http://localhost:8088';

/** Corpo devolvido por /auth/register e /auth/login (AuthAdapter). */
export interface AuthResult {
  userId: number;
  email: string;
  role: string;
  accessToken: string;
  refreshToken: string;
}

/** Cria um APIRequestContext para o gateway; com `token` anexa o Bearer. */
export async function newApiClient(token?: string): Promise<APIRequestContext> {
  return request.newContext({
    baseURL: BASE_URL,
    extraHTTPHeaders: token ? { Authorization: `Bearer ${token}` } : undefined,
  });
}

/** POST /auth/register — registra um usuário (sempre USER: o gateway não
 * passa `role`, D-012). Devolve userId + tokens. */
export async function register(api: APIRequestContext, email: string, password: string): Promise<AuthResult> {
  const response = await api.post('/auth/register', { data: { email, password } });
  expect(response.status(), 'register deve retornar 200').toBe(200);
  return (await response.json()) as AuthResult;
}

/** POST /auth/login — autentica e devolve os tokens (access + refresh). */
export async function login(api: APIRequestContext, email: string, password: string): Promise<AuthResult> {
  const response = await api.post('/auth/login', { data: { email, password } });
  expect(response.status(), 'login deve retornar 200').toBe(200);
  return (await response.json()) as AuthResult;
}