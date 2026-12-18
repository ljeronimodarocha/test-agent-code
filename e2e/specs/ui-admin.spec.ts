import { test, expect } from '@playwright/test';
import { execFileSync } from 'node:child_process';
import { resolve } from 'node:path';
import { adminClient, newRunId, productName, ADMIN_EMAIL } from '../helpers/data';

/**
 * E2E browser — gestão do admin (Fase 9 / Task 06, D-022):
 * login ADMIN na UI -> CRUD de produto (criar/editar/excluir refletindo no
 * catálogo) -> listagens de usuários/pedidos/pagamentos renderizam.
 */

const RUN_ID = newRunId();
const HARNESS = resolve(__dirname, '../harness');

function sh(script: string, ...args: string[]): string {
  return execFileSync(`${HARNESS}/${script}`, args, { encoding: 'utf8' });
}

test.describe('ui admin', () => {
  test.beforeAll(() => {
    sh('stack.sh', 'up', RUN_ID); // port-forwards gateway + UI, seed, baseline
  });

  test.afterAll(() => {
    // Teardown completo: remove os dados do run (cleanup.sh), encerra os
    // port-forwards gateway+UI e restaura o estado (failure-rate/replicas).
    // Evita vazamento de port-forward entre runs (Fase 10 / task 06).
    sh('stack.sh', 'down', RUN_ID);
  });

  test('CRUD de produto + listagens renderizam', async ({ page }) => {
    // Login ADMIN (seed D-012) na UI.
    await page.goto('/login');
    await page.getByLabel('Email').fill(ADMIN_EMAIL);
    await page.getByLabel('Senha').fill('e2e-admin-password');
    await page.getByRole('button', { name: 'Entrar' }).click();
    await expect(page.getByRole('heading', { name: 'Catálogo' })).toBeVisible();

    // 1. Criar produto via /admin/products (formulário da UI).
    const name = productName(RUN_ID, 1);
    await page.getByRole('link', { name: 'Admin: Produtos' }).click();
    await expect(page.getByRole('heading', { name: 'Admin — Produtos' })).toBeVisible();
    await page.getByLabel('Nome').fill(name);
    await page.getByLabel('Descrição').fill('produto criado pelo e2e browser');
    await page.getByLabel('Preço').fill('12.34');
    await page.getByLabel('Estoque').fill('9');
    await page.getByRole('button', { name: 'Criar' }).click();
    await expect(page.locator('.success')).toContainText('criado');
    await expect(page.locator('tr', { hasText: name })).toBeVisible();

    // 2. Reflete no catálogo do cliente.
    await page.getByRole('link', { name: 'Catálogo' }).click();
    await expect(page.locator('tr', { hasText: name })).toBeVisible();

    // 3. Editar (preço) e verificar.
    await page.getByRole('link', { name: 'Admin: Produtos' }).click();
    const row = page.locator('tr', { hasText: name });
    await row.getByRole('button', { name: 'Editar' }).click();
    await expect(page.getByRole('heading', { name: /Editar produto/ })).toBeVisible();
    await page.getByLabel('Preço').fill('20.00');
    await page.getByRole('button', { name: 'Salvar' }).click();
    await expect(page.locator('.success')).toContainText('atualizado');
    await expect(page.locator('tr', { hasText: name }).locator('td', { hasText: '20.00' }))
      .toBeVisible();

    // 4. Excluir e verificar ausência no catálogo.
    await page.locator('tr', { hasText: name }).getByRole('button', { name: 'Excluir' }).click();
    await expect(page.locator('.success')).toContainText('excluído');
    await expect(page.locator('tr', { hasText: name })).toHaveCount(0);
    await page.getByRole('link', { name: 'Catálogo' }).click();
    await expect(page.locator('tr', { hasText: name })).toHaveCount(0);

    // 5. Listagens renderizam (usuários inclui o seed ADMIN).
    await page.getByRole('link', { name: 'Admin: Usuários' }).click();
    await expect(page.getByRole('heading', { name: 'Admin — Usuários' })).toBeVisible();
    await expect(page.locator('td', { hasText: ADMIN_EMAIL })).toBeVisible();

    await page.getByRole('link', { name: 'Admin: Pedidos' }).click();
    await expect(page.getByRole('heading', { name: 'Admin — Pedidos' })).toBeVisible();

    await page.getByRole('link', { name: 'Admin: Pagamentos' }).click();
    await expect(page.getByRole('heading', { name: 'Admin — Pagamentos' })).toBeVisible();
  });
});