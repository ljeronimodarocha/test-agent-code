import { test, expect } from '@playwright/test';
import { execFileSync } from 'node:child_process';
import { resolve } from 'node:path';
import { createUser, userClient, adminClient, createProduct, newRunId } from '../helpers/data';
import { stockForProduct } from '../helpers/db';

/**
 * Falha da saga com compensação (Fase 8 / Task 05, Cenário A): payment
 * falhando (failure-rate=1.0 -> Charge retorna FAILED, sem retry) -> a saga
 * do order-service compensa (libera estoque) -> pedido CANCELLED e carrinho
 * PRESERVADO (o gateway só limpa o carrinho no CONFIRMED).
 *
 * Orquestração do harness via os scripts (D-011 determinismo): failure-rate
 * 1.0 no beforeAll (falha determinística) e cleanup baseline/teardown por
 * runId (D-014). O default 0.3 deixaria o resultado flakey.
 */

const RUN_ID = newRunId();
const HARNESS = resolve(__dirname, '../harness');

function sh(script: string, ...args: string[]): string {
  return execFileSync(`${HARNESS}/${script}`, args, { encoding: 'utf8' });
}

test.describe('falha da saga', () => {
  test.beforeAll(() => {
    sh('failure-mode.sh', 'set', '1.0'); // Charge sempre FAILED -> saga falha determinística
    sh('cleanup.sh', RUN_ID);            // baseline limpo (D-014)
  });

  test.afterAll(() => {
    sh('cleanup.sh', RUN_ID);            // teardown: remove os dados do run
    sh('failure-mode.sh', 'revert');     // volta ao default 0.3
  });

  test('payment falhando -> pedido CANCELLED + carrinho preservado (compensação)', async () => {
    // Register USER + produto próprio (ADMIN) + carrinho.
    const user = await createUser(RUN_ID);
    const admin = await adminClient();
    const product = await createProduct(admin, RUN_ID, 1, { price: 10, stock: 10 });
    await admin.dispose();

    const client = await userClient(user.accessToken);

    const quantity = 2;
    const added = await client.post('/cart/items', { data: { productId: product.id, quantity } });
    expect(added.status(), 'adicionar item deve retornar 200').toBe(200);
    const cartBefore = (await added.json()) as { items: unknown[] };
    expect(cartBefore.items.length).toBe(1);

    // Checkout -> HTTP 500 (saga falhou; corpo {"error": ...}). O pedido já foi
    // persistido como CANCELLED (a saga compensa antes de retornar).
    const checkout = await client.post('/orders/checkout');
    expect(checkout.status(), 'checkout com saga falhou deve retornar 500').toBe(500);
    const errBody = (await checkout.json()) as { error?: string };
    expect(typeof errBody.error, 'corpo de erro deve ter "error"').toBe('string');

    // Order id via GET /orders (lista por userId do token — isolado por runId).
    // Robustez (Fase 11 / task 12): não assume exatamente 1 pedido — retries/runs
    // anteriores podem criar pedidos extras; filtra os CANCELLED e pega o mais
    // recente (maior id).
    const list = await client.get('/orders');
    expect(list.status(), 'listar pedidos deve retornar 200').toBe(200);
    const orders = (await list.json()) as Array<{ id: number; status: string }>;
    const cancelled = orders
      .filter((o) => o.status === 'CANCELLED')
      .sort((a, b) => b.id - a.id)[0];
    expect(cancelled, 'pedido deve existir como CANCELLED').toBeDefined();

    // GET /orders/{id} -> status=CANCELLED (compensação observável).
    const fetched = await client.get(`/orders/${cancelled!.id}`);
    expect(fetched.status()).toBe(200);
    const orderView = (await fetched.json()) as { status: string; id: number };
    expect(orderView.status).toBe('CANCELLED');
    expect(orderView.id).toBe(cancelled!.id);

    // Carrinho PRESERVADO (não limpo — OrderAdapter só limpa no CONFIRMED).
    const cart = await client.get('/cart');
    expect(cart.status()).toBe(200);
    const cartAfter = (await cart.json()) as { items: unknown[] };
    expect(cartAfter.items.length, 'carrinho deve ser preservado (não limpo)').toBe(cartBefore.items.length);
    expect(cartAfter.items.length).toBe(1);

    // Estoque liberado pela compensação (ReserveStock -> ReleaseStock): volta ao baseline.
    const stock = stockForProduct(product.id);
    expect(stock, 'estoque deve ser liberado pela compensação (volta a 10)').toBe(10);

    await client.dispose();
  });
});