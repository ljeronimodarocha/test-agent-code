import { APIRequestContext, expect } from '@playwright/test';
import { newApiClient, register, login } from './api';

/**
 * Helpers de dados (Fase 8 / Task 01): cada spec usa um `runId` próprio e
 * cria dados taggeados (D-014) — não depende do seed residual do cluster:
 * - users.email = e2e-<runId>@estudo.com
 * - products.name = e2e-<runId>-produto-<n> (criados via POST /products, ADMIN)
 * ADMIN seed = e2e-admin@estudo.com (fixo, persiste entre runs — D-012,
 * seed via psql no harness com bcryptjs).
 */

/** Senha fixa dos usuários de teste. O harness seed o ADMIN com o MESMO
 * valor (hash bcrypt via bcryptjs) — manter os dois lado em sincronia. */
export const USER_PASSWORD = 'e2e-user-password';
export const ADMIN_EMAIL = 'e2e-admin@estudo.com';
export const ADMIN_PASSWORD = 'e2e-admin-password';

/** Identificador da execução atual — taggeia todos os dados criados (D-014). */
export function newRunId(): string {
  return `${Date.now()}-${Math.random().toString(36).slice(2, 8)}`;
}

/** E-mail único por spec (users.email = e2e-<runId>@estudo.com). */
export function userEmail(runId: string): string {
  return `e2e-${runId}@estudo.com`;
}

/** Nome do produto próprio (products.name = e2e-<runId>-produto-<n>). */
export function productName(runId: string, n: number): string {
  return `e2e-${runId}-produto-${n}`;
}

/** Visão de produto devolvida pelo gateway (CatalogAdapter.toView). */
export interface ProductView {
  id: number;
  name: string;
  description: string | null;
  price: number;
  category: string;
  stock: number;
}

/** Registra um usuário novo (e-mail do runId) e faz login — devolve userId
 * + accessToken. Espelha o fluxo feliz: Register USER -> login -> token. */
export async function createUser(runId: string): Promise<{ userId: number; email: string; accessToken: string }> {
  const email = userEmail(runId);
  const anon = await newApiClient();
  await register(anon, email, USER_PASSWORD);
  const auth = await login(anon, email, USER_PASSWORD);
  await anon.dispose();
  return { userId: auth.userId, email, accessToken: auth.accessToken };
}

/** Cliente autenticado (Bearer) para o usuário do runId. */
export async function userClient(accessToken: string): Promise<APIRequestContext> {
  return newApiClient(accessToken);
}

/** Cliente autenticado como ADMIN (seed do harness, D-012) — usado para
 * criar produtos próprios via POST /products (rota exige role ADMIN). */
export async function adminClient(): Promise<APIRequestContext> {
  const anon = await newApiClient();
  const auth = await login(anon, ADMIN_EMAIL, ADMIN_PASSWORD);
  await anon.dispose();
  return newApiClient(auth.accessToken);
}

/** Cria um produto próprio via POST /products (ADMIN) com estoque conhecido.
 * O gateway não envia `category` -> catalog usa a categoria default ("geral"). */
export async function createProduct(
  admin: APIRequestContext,
  runId: string,
  n: number,
  opts: { price?: number; stock?: number } = {},
): Promise<ProductView> {
  const price = opts.price ?? 10;
  const stock = opts.stock ?? 100;
  const response = await admin.post('/products', {
    data: {
      name: productName(runId, n),
      description: `produto de teste do run ${runId}`,
      price,
      stock,
    },
  });
  expect(response.status(), 'criar produto deve retornar 200').toBe(200);
  return (await response.json()) as ProductView;
}