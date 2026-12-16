// Load test do catalog-service (Fase 5 / Task 05).
// Cenario de leitura: ListProducts (GET /products paginado) + GetProduct
// (GET /products/{id}) via o gateway (REST -> gRPC). Leituras de produto sao
// PUBLIC (sem auth). Mede latencia (p50/p95/p99), throughput e erros.
//
// Uso:
//   k6 run load-catalog.js
//   RATE=50 DURATION=20s k6 run load-catalog.js
//   BASE_URL=http://localhost:8088 k6 run load-catalog.js
//
// O rate do constant-arrival-rate e em iteracoes/s; cada iteracao faz 2
// requisicoes (list + get), logo o throughput HTTP total ~= 2 * rate.

import http from 'k6/http';
import { check } from 'k6';

const BASE = __ENV.BASE_URL || 'http://localhost:8088';
const RATE = Number(__ENV.RATE || 50);      // iteracoes/s
const DURATION = __ENV.DURATION || '20s';

export const options = {
  summaryTrendStats: ['avg', 'min', 'max', 'p(50)', 'p(95)', 'p(99)'],
  scenarios: {
    catalog_reads: {
      executor: 'constant-arrival-rate',
      rate: RATE,
      timeUnit: '1s',
      duration: DURATION,
      preAllocatedVUs: 50,
      maxVUs: 200,
    },
  },
  thresholds: {
    http_req_failed: ['rate<0.05'],
    http_req_duration: ['p(95)<3000'],
  },
};

export default function () {
  const list = http.get(`${BASE}/products?page=0&page_size=20`);
  check(list, { 'list_products 200': (r) => r.status === 200 });

  const get = http.get(`${BASE}/products/3`);
  check(get, { 'get_product 200': (r) => r.status === 200 });
}