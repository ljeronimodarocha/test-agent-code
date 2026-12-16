# .agents/docs/ — Índice da Documentação

Documentação de suporte do projeto. O ponto de entrada geral é o `AGENTS.md` na raiz.

| Arquivo | Conteúdo |
|---|---|
| `visao-geral.md` | Visão geral do estudo, escopo e critérios de sucesso |
| `discussoes.md` | Trade-offs, dúvidas e questões abertas (registrar novas dúvidas aqui) |
| `decisoes-tecnicas.md` | ADRs — decisões técnicas fechadas |

## Relacionamentos

- `ROADMAP.md` (raiz) é o **plano mestre** — fonte da verdade.
- `ARCHITECTURE.md` (raiz) descreve a **arquitetura-alvo**.
- `.agents/plans/` contém os **planos por fase**, cada um com pasta `tasks/`.

## Como contribuir

- Nova dúvida ou trade-off → adicionar entrada em `discussoes.md` (formato: contexto → opções → status).
- Decisão nova ou mudança de decisão → adicionar/amendar ADR em `decisoes-tecnicas.md` e linkar a discussão correspondente.
- Não criar arquivos avulsos nesta pasta sem registrá-los neste índice.