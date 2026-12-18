import { test, expect } from '@playwright/test';
import { execFileSync } from 'node:child_process';
import { resolve } from 'node:path';
import { createUser, newRunId, userEmail } from '../helpers/data';

/**
 * E2E browser — auth/guards (Fase 9 / Task 06, D-022):
 * login inválido -> mensagem de erro; USER acessando /admin/* -> redireciona
 * ao catálogo; não autenticado -> /login.
 */

const RUN_ID = newRunId();
const HARNESS = resolve(__dirname, '../harness');

function sh(script: string, ...args: string[]): string {
  return execFileSync(`${HARNESS}/${script}`, args, { encoding: 'utf8' });
}

test.describe('ui auth', () => {
  test.beforeAll(() => {
    sh('stack.sh', 'up', RUN_ID); // port-forwards gateway + UI, seed, baseline
  });

  test.afterAll(() => {
    // Teardown completo: remove os dados do run (cleanup.sh), encerra os
    // port-forwards gateway+UI e restaura o estado (failure-rate/replicas).
    // Evita vazamento de port-forward entre runs (Fase 10 / task 06).
    sh('stack.sh', 'down', RUN_ID);
  });

  test('login inválido mostra erro; guard por role e por autenticação', async ({ page }) => {
    // 1. Login inválido -> mensagem de erro na página.
    await page.goto('/login');
    await page.getByLabel('Email').fill(userEmail(RUN_ID));
    await page.getByLabel('Senha').fill('senha-errada');
    await page.getByRole('button', { name: 'Entrar' }).click();
    await expect(page.locator('.error')).toBeVisible();

    // 2. Não autenticado -> rota protegida cai no /login.
    await page.goto('/cart');
    await expect(page.getByRole('heading', { name: 'Login' })).toBeVisible();

    // 3. USER acessando /admin/* -> redireciona ao catálogo (guard da UI).
    const user = await createUser(RUN_ID);
    await page.goto('/login');
    await page.getByLabel('Email').fill(user.email);
    await page.getByLabel('Senha').fill('e2e-user-password');
    await page.getByRole('button', { name: 'Entrar' }).click();
    // (o login pode cair em qualquer rota autenticada conforme o `from` do
    // history.state — o que importa aqui é o guard admin, testado abaixo.)
    await expect(page).not.toHaveURL(/\/login$/);
    await page.goto('/admin/users');
    await expect(page.getByRole('heading', { name: 'Catálogo' })).toBeVisible();
    expect(page.url()).toMatch(/\/$/);
  });
});