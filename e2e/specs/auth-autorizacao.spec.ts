import { test, expect } from '@playwright/test';
import { execFileSync } from 'node:child_process';
import { resolve } from 'node:path';
import { createUser, userClient, adminClient, createProduct, newRunId, productName } from '../helpers/data';
import { newApiClient } from '../helpers/api';

/**
 * Auth/autorização por rota (Fase 8 / Task 06): valida as políticas do gateway
 * ponta a ponta — 401 sem token (rotas AUTHENTICATED), 403 com token USER em
 * rota ADMIN (products-create), 200 com token ADMIN, 401 com token inválido
 * (fail-closed). Sem payment/saga — só rotas e tokens.
 *
 * RoutePolicies: PUBLIC (auth/products-list/get), ADMIN (products-create/update/
 * delete), AUTHENTICATED (cart/orders/notifications); rota desconhecida ->
 * AUTHENTICATED (fail-closed). GrpcBridge: claims null em não-PUBLIC -> 401;
 * role != ADMIN em rota ADMIN -> 403 "role ADMIN necessario para esta rota".
 * ADMIN via seed psql (D-012). Orquestração: cleanup.sh por runId (D-014).
 */

const RUN_ID = newRunId();
const HARNESS = resolve(__dirname, '../harness');

function sh(script: string, ...args: string[]): string {
  return execFileSync(`${HARNESS}/${script}`, args, { encoding: 'utf8' });
}

test.describe('auth/autorizacao', () => {
  test.beforeAll(() => {
    sh('cleanup.sh', RUN_ID); // baseline limpo (D-014)
  });

  test.afterAll(() => {
    sh('cleanup.sh', RUN_ID); // teardown: remove os dados do run
  });

  test('políticas por rota: 401 sem token, 403 USER, 200 ADMIN, 401 token inválido', async () => {
    // Register USER + clientes: anon (sem token), USER, ADMIN (seed D-012), inválido.
    const user = await createUser(RUN_ID);
    const anon = await newApiClient();               // sem header Authorization
    const asUser = await userClient(user.accessToken); // token USER
    const admin = await adminClient();               // token ADMIN (seed)
    const invalid = await newApiClient('invalido');  // token inválido (fail-closed)

    // 2. Sem token -> 401 em rotas AUTHENTICATED (cart/orders/notifications).
    for (const route of ['/cart', '/orders', '/notifications']) {
      const res = await anon.get(route);
      expect(res.status(), `sem token em ${route} deve retornar 401`).toBe(401);
      const body = (await res.json()) as { error?: string };
      expect(typeof body.error, `corpo de erro em ${route} deve ter "error"`).toBe('string');
    }

    // 3. Token USER -> POST /products (rota ADMIN) -> 403.
    const userCreate = await asUser.post('/products', {
      data: { name: productName(RUN_ID, 2), description: 'teste 403 USER', price: 10, stock: 5 },
    });
    expect(userCreate.status(), 'USER criando produto (rota ADMIN) deve retornar 403').toBe(403);
    const forbidden = (await userCreate.json()) as { error?: string };
    expect(forbidden.error, 'mensagem 403 deve mencionar ADMIN').toContain('ADMIN');

    // 4. Token ADMIN -> POST /products -> 200 (cria produto; id para cleanup).
    const product = await createProduct(admin, RUN_ID, 1, { price: 10, stock: 10 });
    expect(product.id, 'ADMIN criando produto deve retornar 200 com id').toBeGreaterThan(0);

    // 5. Token inválido -> GET /cart -> 401 (fail-closed).
    const invalidRes = await invalid.get('/cart');
    expect(invalidRes.status(), 'token inválido deve retornar 401 (fail-closed)').toBe(401);

    // 6. (opcional) Token USER em rota AUTHENTICATED (GET /cart) -> 200.
    const userCart = await asUser.get('/cart');
    expect(userCart.status(), 'USER em rota AUTHENTICATED deve retornar 200').toBe(200);

    await anon.dispose();
    await asUser.dispose();
    await admin.dispose();
    await invalid.dispose();
  });
});