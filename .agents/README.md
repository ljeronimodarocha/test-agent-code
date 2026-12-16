# .agents/ — Pasta de apoio ao desenvolvimento guiado por IA

Esta é a **pasta padrão** onde agentes de IA criam arquivos que auxiliam o desenvolvimento
guiado por IA. A raiz do repositório fica reservada apenas para os documentos-mestre
(`AGENTS.md`, `ROADMAP.md`, `ARCHITECTURE.md`, `README.md`).

## Estrutura

```
.agents/
├── README.md      # este arquivo — o que é esta pasta
├── docs/          # documentação, discussões e decisões técnicas (ADRs)
└── plans/         # planos por fase; cada plano tem pasta tasks/
```

## O que vive aqui

- `docs/` — documentação de suporte (visão geral, discussões/trade-offs, ADRs).
- `plans/` — planos por fase e suas tasks executáveis.
- Arquivos avulsos de auxílio à IA (rascunhos, notas de trabalho, checklists de
  acompanhamento, artefatos gerados) — conforme a regra 8 do `AGENTS.md` na raiz.

## Regras

1. Todo arquivo criado por um agente para auxiliar o desenvolvimento guiado por IA deve
   viver nesta pasta (`.agents/`), não na raiz.
2. Documentos que são *fonte da verdade* (decisões fechadas, plano mestre, arquitetura)
   permanecem na raiz ou em `.agents/docs/` conforme o mapa do `AGENTS.md`.
3. Idioma: português (pt-BR). Nomes de arquivos/pastas: kebab-case, minúsculas, sem acentos.