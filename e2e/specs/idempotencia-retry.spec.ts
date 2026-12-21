import { test, expect, type APIResponse } from '@playwright/test';
import { execFileSync } from 'node:child_process';
import { resolve } from 'node:path';
import { createUser, userClient, adminClient, createProduct, newRunId } from '../helpers/data';
import { assertSinglePayment, paymentsForOrder } from '../helpers/db';

/**
 * Idempotência + retry/backoff (Fase 8 / Task 05, Cenário B): payment DOWN
 * (replicas=0) -> Charge UNAVAILABLE -> GrpcRetry (200->400ms, jitter, 3
 * tentativas) esgota -> saga falha -> HTTP 500, pedido CANCELLED (sem linha de
 * payment: o payment-service nem foi acionado). Payment UP -> checkout NOVO
 * (novo pedido, nova key order-<id>) -> CONFIRMED. Assert de idempotência no
 * banco (D-013): 1 payment por pedido confirmado, key única, sem duplicatas.
 *
 * failure-rate 0.0 no beforeAll torna a recuperação determinística (o default
 * 0.3 deixaria o checkout de recuperação flakey). Orquestração via os scripts
 * do harness (payment-down.sh + cleanup.sh), D-011/D-014.
 */

const RUN_ID = newRunId();
const HARNESS = resolve(__dirname, '../harness');

function sh(script: string, ...args: string[]): string {
  return execFileSync(`${HARNESS}/${script}`, args, { encoding: 'utf8' });
}

test.describe('idempotência + retry/backoff', () => {
  test.beforeAll(() => {
    sh('failure-mode.sh', 'set', '0.0'); // recuperação determinística
    sh('cleanup.sh', RUN_ID);            // baseline limpo (D-014)
  });

  test.afterAll(() => {
    sh('cleanup.sh', RUN_ID);            // teardown: remove os dados do run
    sh('payment-down.sh', 'up');         // garante payment re-escalado (replicas=1)
    sh('failure-mode.sh', 'revert');     // volta ao default 0.3
  });

  test('payment down -> UNAVAILABLE esgota -> CANCELLED; recupera -> CONFIRMED; idempotência', async () => {
    // Timeout maior: orquestração do harness (payment-down up ~30s de startup).
    test.setTimeout(150_000);

    // Register USER + produto próprio (ADMIN) + carrinho.
    const user = await createUser(RUN_ID);
    const admin = await adminClient();
    const product = await createProduct(admin, RUN_ID, 1, { price: 10, stock: 10 });
    await admin.dispose();

    const client = await userClient(user.accessToken);
    const quantity = 2;
    const added = await client.post('/cart/items', { data: { productId: product.id, quantity } });
    expect(added.status(), 'adicionar item deve retornar 200').toBe(200);

    // 1. Payment DOWN -> checkout -> Charge UNAVAILABLE (retry esgota) -> 500/CANCELLED.
    sh('payment-down.sh', 'down');
    const checkout1 = await client.post('/orders/checkout');
    expect(checkout1.status(), 'checkout com payment down deve retornar 500').toBe(500);

    // Order id do pedido cancelado via GET /orders (ainda há só 1 pedido).
    const list1 = await client.get('/orders');
    expect(list1.status()).toBe(200);
    const orders1 = (await list1.json()) as Array<{ id: number; status: string }>;
    const cancelled = orders1.find((o) => o.status === 'CANCELLED');
    expect(cancelled, 'pedido com payment down deve ser CANCELLED').toBeDefined();

    // 2. Payment UP -> checkout NOVO (novo pedido, nova key) -> CONFIRMED.
    sh('payment-down.sh', 'up');
    // Retenta o checkout de recuperação via expect.poll (Fase 11 / task 12,
    // D-028): logo após o scale-up o payment pode ainda não estar pronto
    // (readiness race) e o canal gRPC do order-service precisa reconectar. O
    // backend já retenta Charge em DEADLINE (GrpcRetry.callIdempotent); o poll é
    // defesa em profundidade. Cada tentativa cria um pedido novo (key order-<id>),
    // então a idempotência do pedido confirmado permanece válida (D-003/D-013).
    let lastCheckout2: APIResponse;
    await expect
      .poll(
        async () => {
          lastCheckout2 = await client.post('/orders/checkout');
          return lastCheckout2.status();
        },
        { timeout: 60_000, intervals: [3_000], message: 'checkout após recuperação deve retornar 200' },
      )
      .toBe(200);
    const order2 = (await lastCheckout2!.json()) as { id: number; status: string };
    expect(order2.status).toBe('CONFIRMED');

    // 3. Assert de idempotência no banco (D-013).
    // Pedido confirmado: exatamente 1 payment, key `order-<id>`, sem duplicata.
    const payment = assertSinglePayment(order2.id);
    expect(payment.idempotencyKey).toBe(`order-${order2.id}`);
    expect(payment.status).toBe('APPROVED');

    // Pedido cancelado com payment down: Charge foi UNAVAILABLE (o payment-service
    // nem foi acionado) -> nenhuma linha de payment (assert conforme o comportamento).
    const cancelledPayments = paymentsForOrder(cancelled!.id);
    expect(cancelledPayments.length, 'pedido cancelado com payment down não deve ter payment').toBe(0);

    await client.dispose();
  });
});