import { defineConfig } from '@playwright/test';

/**
 * Config da suíte E2E (Fase 8 / Task 01, API-only; estendida na Fase 9 /
 * Task 06 com o projeto browser — D-022/ADR-015 reabre D-011).
 *
 * Dois projetos:
 * - `api`: specs API-only (Fase 8) contra o gateway via port-forward
 *   (kubectl -n estudo port-forward svc/gateway 8088:8088; ou E2E_BASE_URL).
 * - `ui-browser`: specs browser (chromium, Fase 9) contra a UI implantada
 *   no cluster (port-forward do service `ui` 18080→80; ou E2E_UI_URL).
 *   O teste browser atinge a UI, que proxya /api ao gateway (task 05).
 *
 * workers=1: o estado é compartilhado no cluster e cada spec usa um runId
 * determinístico (dados taggeados por runId — D-014).
 *
 * retries=1 (Fase 11 / task 12, D-028): rede de segurança contra a flakiness
 * residual (restarts do payment). A raiz é endereçada no backend (GrpcRetry
 * retenta Charge em DEADLINE) + expect.poll nas specs; o retry do Playwright
 * cobre casos extremos. Cada retry re-executa o módulo (novo runId/usuário —
 * newRunId é único por module load), então os dados do run anterior são órfãos
 * e o cleanup por runId não os cobre (aceito; são taggeados por e-mail).
 *
 * Timeouts: checkout com saga ~4s (deadline do CreateOrder no gateway);
 * poll de notificação ~10s (eventual via RabbitMQ). O timeout global de 60s
 * cobre o pior caso (saga + retries + poll).
 */
export default defineConfig({
  testDir: './specs',
  fullyParallel: false,
  workers: 1,
  retries: 1,
  timeout: 60_000,
  expect: { timeout: 10_000 },
  reporter: [['list']],
  projects: [
    {
      name: 'api',
      testMatch: /^(?!.*\/ui-).*\.spec\.ts$/,
      use: {
        baseURL: process.env.E2E_BASE_URL ?? 'http://localhost:8088',
      },
    },
    {
      name: 'ui-browser',
      testMatch: /\/ui-.*\.spec\.ts$/,
      use: {
        baseURL: process.env.E2E_UI_URL ?? 'http://localhost:18080',
      },
    },
  ],
});