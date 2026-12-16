# Task 05 — Load test no catalog

**Plano:** `.agents/plans/fase-5-endurecimento/plano.md`
**Status:** concluída
**Dependências:** 02

## Objetivo

Rodar um load test no `catalog-service` (leitura pesada) medindo latência e throughput, validando cache e escala.

## Passos

1. Escolher a ferramenta (k6 ou ghz) e escrever um cenário de leitura (ListProducts/GetProduct).
2. Definir carga-alvo (ex.: N req/s por T segundos) e métricas (p50/p95/p99, throughput, erros).
3. Rodar o load test contra o catalog com cache Redis ativo.
4. Comparar com/sem cache e registrar os resultados.
5. (Opcional) Testar escala isolada do catalog (`docker compose up --scale`).

## Critérios de aceitação

- [x] Load test roda e produz métricas de latência/throughput.
- [x] Resultado compara cache ativo vs inativo.
- [x] (Opcional) Escala do catalog verificada isoladamente.

## Notas

Suporta o critério "escalar só o catalog sem mexer nos outros". Catalog é o serviço de leitura pesada (extração didática de cache).

**Ferramenta:** k6 v2.4.0 (binário baixado em `/tmp/opencode/k6/`; rede OK). Cenário commitado em `.agents/load-tests/fase-5-load-catalog.js` — `constant-arrival-rate`, leituras `ListProducts` (GET /products paginado) + `GetProduct` (GET /products/{id}) via gateway (8088; ambas PUBLIC, sem auth). Métricas: p50/p95/p99, throughput, erros (thresholds: <5% falhas, p95<3s).

**Toggle de cache (implementado):** `catalog.cache.enabled` no `CacheConfig` — `@ConditionalOnProperty`: `true` (default) → `RedisCacheManager` (TTL 60s); `false` → `NoOpCacheManager` (cache desligado). Permitiu comparar ativo vs inativo com o mesmo binário.

**Carga-alvo:** 50 iterações/s (≈100 req/s HTTP, 2 req por iteração) por 20s.

**Criterio 1+2 — comparação cache ON vs OFF (mesma carga):**
- Cache **ON**: 2000 req, 0% erros, avg=4.28ms, **p(50)=1.89ms, p(95)=4.38ms, p(99)=56.93ms**, throughput ~100 req/s. Saída: `/tmp/opencode/k6-cache-on.txt`.
- Cache **OFF**: 2002 req, 0% erros, avg=5.30ms, **p(50)=2.73ms, p(95)=6.04ms, p(99)=88.81ms**, throughput ~100 req/s. Saída: `/tmp/opencode/k6-cache-off.txt`.
- Conclusão: cache ON é ~30% mais rápido em p50/p95/p99 (1.89→2.73 / 4.38→6.04 / 56.93→88.81ms); throughput igual (gargalo é o banco, não o volume). Cache reduz latência da leitura pesada — valoriza o cache Redis.

**Criterio 3 (opcional) — escala isolada verificada:** o catalog não está no docker-compose (compose = só infra), então a escala foi feita com processo direto (mesma mecânica do `docker compose up --scale`: instância extra sem tocar os outros serviços). Subiu-se a 2ª réplica com `-Dgrpc.server.port=9096 -Dserver.port=8096`, compartilhando o mesmo Postgres (5434) e Redis (6379). Verificador `ScaleCheck` (commitado em `.agents/load-tests/ScaleCheck.java`) leu de ambas as replicas: **replica-1 (9091) e replica-2 (9096) → ListProducts total=2, GetProduct id=3 "Mouse sem fio v2" stock=9 — dados idênticos**. Health 200 em 8091 e 8096. Escala do catalog isoladamente confirmada; demais serviços não foram tocados.