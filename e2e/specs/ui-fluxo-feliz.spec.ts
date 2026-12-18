import { test, expect } from '@playwright/test';
import { execFileSync } from 'node:child_process';
import { resolve } from 'node:path';
import { createUser, adminClient, createProduct, newRunId } from '../helpers/data';

/**
 * E2E browser — fluxo feliz do cliente (Fase 9 / Task 06, D-022):
 * login USER na UI -> catálogo -> adicionar ao carrinho -> checkout ->
 * CONFIRMED (navega ao detalhe do pedido) -> notificação (poll).
 *
 * O browser atinge a UI (service `ui`, proxy /api -> gateway). O produto é
 * criado via API (ADMIN seed, D-012); o usuário via API (createUser).
 * Pagamento determinístico (failure-mode 0.0) + cleanup por runId (D-014).
 */

const RUN_ID = newRunId();
const HARNESS = resolve(__dirname, '../harness');

function sh(script: string, ...args: string[]): string {
  return execFileSync(`${HARNESS}/${script}`, args, { encoding: 'utf8' });
}

test.describe('ui fluxo feliz', () => {
  test.beforeAll(() => {
    sh('stack.sh', 'up', RUN_ID); // port-forwards gateway + UI, seed, baseline
    sh('failure-mode.sh', 'set', '0.0'); // pagamento determinístico
  });

  test.afterAll(() => {
    // Teardown completo: remove os dados do run, encerra os port-forwards
    // gateway+UI e restaura o estado (failure-rate volta ao default 0.3 e
    // payment replicas=1 — stack.sh down engloba cleanup.sh + failure-mode revert).
    // Evita vazamento de port-forward entre runs (Fase 10 / task 06).
    sh('stack.sh', 'down', RUN_ID);
  });

  test('login -> carrinho -> checkout CONFIRMED -> detalhe -> notificação', async ({ page }) => {
    // Usuário + produto próprio via API (dados taggeados por runId, D-014).
    const user = await createUser(RUN_ID);
    const admin = await adminClient();
    const product = await createProduct(admin, RUN_ID, 1, { price: 10, stock: 10 });
    await admin.dispose();

    // 1. Login na UI -> catálogo.
    await page.goto('/login');
    await page.getByLabel('Email').fill(user.email);
    await page.getByLabel('Senha').fill('e2e-user-password');
    await page.getByRole('button', { name: 'Entrar' }).click();
    await expect(page.getByRole('heading', { name: 'Catálogo' })).toBeVisible();

    // 2. Adicionar ao carrinho (quantidade 2).
    const row = page.locator('tr', { hasText: product.name });
    await row.locator('input[type="number"]').fill('2');
    await row.getByRole('button', { name: 'Adicionar' }).click();
    await expect(page.locator('.success')).toContainText('adicionado ao carrinho');

    // 3. Ir ao carrinho e dar checkout (retry: DEADLINE_EXCEEDED transitório
    // pode cancelar o pedido; em falha o carrinho é preservado -> Recarregar
    // limpa o erro e o checkout pode ser repetido).
    await page.getByRole('link', { name: 'Carrinho' }).click();
    await expect(page.getByRole('heading', { name: 'Carrinho' })).toBeVisible();

    let confirmed = false;
    for (let attempt = 1; attempt < 6 && !confirmed; attempt += 1) {
      await page.getByRole('button', { name: 'Checkout' }).click();
      try {
        await page.waitForURL(/\/orders\/\d+$/, { timeout: 15_000 });
        confirmed = true;
      } catch {
        const recarregar = page.getByRole('button', { name: 'Recarregar' });
        if ((await recarregar.count()) > 0) {
          await recarregar.click();
        }
      }
    }
    expect(confirmed, 'checkout deve chegar a CONFIRMED').toBe(true);

    // 4. Detalhe do pedido: CONFIRMED.
    const orderId = Number(page.url().match(/\/orders\/(\d+)/)?.[1]);
    expect(orderId).toBeGreaterThan(0);
    await expect(page.getByRole('heading', { name: 'Pedido' })).toBeVisible();
    await expect(page.locator('.badge-CONFIRMED')).toHaveText('CONFIRMED');

    // 5. Meus pedidos: o pedido aparece com badge CONFIRMED.
    await page.getByRole('link', { name: 'Pedidos' }).click();
    await expect(page.getByRole('heading', { name: 'Meus pedidos' })).toBeVisible();
    await expect(page.locator('tr', { hasText: `#${orderId}` })).toBeVisible();
    await expect(page.locator('tr', { hasText: `#${orderId}` }).locator('.badge-CONFIRMED'))
      .toHaveText('CONFIRMED');

    // 6. Notificação order.confirmed — eventual (RabbitMQ) -> poll com o
    // botão Atualizar (payload contains "order_id":<id>,").
    await page.getByRole('link', { name: 'Notificações' }).click();
    await expect(page.getByRole('heading', { name: 'Notificações' })).toBeVisible();
    const confirmedNotification = page.locator('td.payload', {
      hasText: `"order_id":${orderId},`
    });
    let found = false;
    for (let i = 0; i < 6 && !found; i += 1) {
      await page.getByRole('button', { name: 'Atualizar' }).click();
      found = (await confirmedNotification.count()) > 0;
      if (!found) {
        await page.waitForTimeout(2000);
      }
    }
    expect(found, 'notificação order.confirmed deve aparecer').toBe(true);
  });
});