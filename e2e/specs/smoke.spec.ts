import { test, expect } from '@playwright/test';

/**
 * Smoke test API-only contra o gateway (Fase 8 / Task 01, scaffold).
 * As specs do plano ja existem: fluxo-feliz, falha-saga, idempotencia-retry,
 * auth-autorizacao (tasks 04–06) + 3 specs browser da UI (Fase 9 / Task 06:
 * ui-fluxo-feliz, ui-admin, ui-auth).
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