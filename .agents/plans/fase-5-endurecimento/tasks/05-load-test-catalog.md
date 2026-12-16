# Task 05 — Load test no catalog

**Plano:** `.agents/plans/fase-5-endurecimento/plano.md`
**Status:** pendente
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

- [ ] Load test roda e produz métricas de latência/throughput.
- [ ] Resultado compara cache ativo vs inativo.
- [ ] (Opcional) Escala do catalog verificada isoladamente.

## Notas

Suporta o critério "escalar só o catalog sem mexer nos outros". Catalog é o serviço de leitura pesada (extração didática de cache).