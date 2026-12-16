import { defineConfig } from '@playwright/test';

/**
 * Config da suíte E2E (Fase 8 / Task 01) — API-only, sem browser (D-011).
 *
 * Aponta para o gateway via port-forward do cluster kind `estudo` (D-011):
 *   kubectl -n estudo port-forward deploy/gateway 8088:8088
 * (ou defina E2E_BASE_URL para outro endereço).
 *
 * workers=1: o estado é compartilhado no cluster e cada spec usa um runId
 * determinístico (dados taggeados por runId — D-014).
 *
 * Timeouts: checkout com saga ~4s (deadline do CreateOrder no gateway);
 * poll de notificação ~10s (eventual via RabbitMQ). O timeout global de 60s
 * cobre o pior caso (saga + retries + poll).
 */
export default defineConfig({
  testDir: './specs',
  fullyParallel: false,
  workers: 1,
  retries: 0,
  timeout: 60_000,
  expect: { timeout: 10_000 },
  reporter: [['list']],
  use: {
    baseURL: process.env.E2E_BASE_URL ?? 'http://localhost:8088',
  },
});