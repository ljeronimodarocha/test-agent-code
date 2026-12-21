import { test, expect, type APIResponse } from '@playwright/test';
import { execFileSync } from 'node:child_process';
import { resolve } from 'node:path';
import { createUser, userClient, adminClient, createProduct, newRunId, userEmail } from '../helpers/data';
import { waitForEvent } from '../helpers/events';
import { assertSinglePayment, userIdByEmail } from '../helpers/db';

/**
 * Fluxo feliz ponta a ponta (Fase 8 / Task 04): registrar -> produto próprio
 * (ADMIN seed, D-012) -> carrinho -> checkout CONFIRMED -> carrinho limpo ->
 * notificação order.confirmed (eventual, poll) -> 1 payment com key única
 * (assert no banco, D-013).
 *
 * Orquestração do harness via os scripts da Task 02/03 (D-011 determinismo):
 * failure-rate 0.0 no beforeAll (o default 0.3 deixaria o checkout flakey) e
 * cleanup baseline/teardown por runId (D-014).
 */

const RUN_ID = newRunId();
const HARNESS = resolve(__dirname, '../harness');

function sh(script: string, ...args: string[]): string {
  return execFileSync(`${HARNESS}/${script}`, args, { encoding: 'utf8' });
}

test.describe('fluxo feliz', () => {
  test.beforeAll(() => {
    sh('failure-mode.sh', 'set', '0.0'); // pagamento determinístico (D-011)
    sh('cleanup.sh', RUN_ID);            // baseline limpo (D-014)
  });

  test.afterAll(() => {
    sh('cleanup.sh', RUN_ID);            // teardown: remove os dados do run
    sh('failure-mode.sh', 'revert');     // volta ao default 0.3
  });

  test('registro -> carrinho -> checkout CONFIRMED -> notificação -> 1 payment', async () => {
    // 3. Register USER (e-mail do runId) + login -> accessToken.
    const user = await createUser(RUN_ID);
    expect(user.email).toBe(userEmail(RUN_ID));
    expect(user.userId).toBeGreaterThan(0);

    // 4. Produto próprio via ADMIN seed (POST /products exige role ADMIN).
    const admin = await adminClient();
    const product = await createProduct(admin, RUN_ID, 1, { price: 10, stock: 10 });
    await admin.dispose();

    const client = await userClient(user.accessToken);

    // 5. Adicionar ao carrinho (item + total).
    const quantity = 2;
    const added = await client.post('/cart/items', { data: { productId: product.id, quantity } });
    expect(added.status(), 'adicionar item deve retornar 200').toBe(200);
    const cartView = (await added.json()) as { items: unknown[]; total: number };
    expect(cartView.items.length).toBe(1);
    expect(cartView.total).toBe(product.price * quantity);

    // 6. Checkout -> HTTP 200, status=CONFIRMED, total = soma dos itens.
    // Retry via expect.poll (Fase 11 / task 12, D-028): restarts do payment na
    // suíte podem deixar o canal gRPC order->payment instável (DEADLINE_EXCEEDED
    // transitório). O backend já retenta Charge em DEADLINE (GrpcRetry
    // .callIdempotent, doubly-safe pela key); o poll é defesa em profundidade.
    // Cada tentativa falhada cria um pedido CANCELLED (carrinho preservado); a
    // bem-sucedida cria o CONFIRMED (carrinho limpo) — a idempotência do pedido
    // confirmado segue válida (key order-<id>).
    let lastCheckout: APIResponse;
    await expect
      .poll(
        async () => {
          lastCheckout = await client.post('/orders/checkout');
          return lastCheckout.status();
        },
        { timeout: 30_000, intervals: [3_000], message: 'checkout deve retornar 200' },
      )
      .toBe(200);
    const order = (await lastCheckout!.json()) as { id: number; status: string; total: number };
    expect(order.status).toBe('CONFIRMED');
    expect(order.total).toBe(product.price * quantity);

    // 7. Carrinho limpo após CONFIRMED (o gateway limpa no CONFIRMED).
    const cart = await client.get('/cart');
    expect(cart.status()).toBe(200);
    const cartAfter = (await cart.json()) as { items: unknown[] };
    expect(cartAfter.items.length).toBe(0);

    // 8. GET /orders/{id} -> CONFIRMED.
    const fetched = await client.get(`/orders/${order.id}`);
    expect(fetched.status()).toBe(200);
    const orderView = (await fetched.json()) as { status: string };
    expect(orderView.status).toBe('CONFIRMED');

    // 9. Notificação order.confirmed — eventual (RabbitMQ) -> poll ~10s.
    const notification = await waitForEvent(client, 'order.confirmed', order.id);
    expect(notification.eventType).toBe('order.confirmed');
    const payload = JSON.parse(notification.payload) as { order_id?: unknown };
    expect(String(payload.order_id)).toBe(String(order.id));

    // 10. Assert no banco (D-013): exatamente 1 payment, key `order-<id>`.
    const payment = assertSinglePayment(order.id);
    expect(payment.idempotencyKey).toBe(`order-${order.id}`);

    // O usuário do runId existe no auth_db (taggeado por e-mail, D-014).
    expect(userIdByEmail(user.email)).toBe(user.userId);

    await client.dispose();
  });
});