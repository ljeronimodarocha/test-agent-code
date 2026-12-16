import { test, expect } from '@playwright/test';

/**
 * Placeholder da Task 01 (scaffold): smoke test API-only contra o gateway.
 * As specs do plano (fluxo-feliz, falha-saga, idempotencia-retry,
 * auth-autorizacao) chegam nas tasks 04–06.
 *
 * Exige o port-forward do gateway (D-011):
 *   kubectl -n estudo port-forward deploy/gateway 8088:8088
 */
test('smoke — gateway responde no health', async ({ request }) => {
  const response = await request.get('/actuator/health');
  expect(response.status()).toBe(200);
  const body = await response.json();
  expect(body.status).toBe('UP');
});