# ADR 0016 — Agrupamento do Hub de Plugins por Intenção de Estudo e Ponte FSRS → Conversa (Onda UX-2)

- **Status:** Aceito e Implementado (Etapa 17 — `e17-fechada`)
- **Data:** 23/11/2026
- **Decisores:** Equipe LexiCage AI

## Contexto

Com 12 plugins registrados no `PluginRegistry`, a lista plana na `PluginStoreScreen` cria competição visual entre ferramentas que resolvem a mesma intenção (ex.: 3 plugins de leitura, 2 de áudio/shadowing, 3 de diálogo). Além disso, após revisar uma palavra no `FSRSFlashcardsWorkspace`, o aluno precisa fechar o modal manualmente, navegar para a aba Conversa e lembrar qual palavra revisou para usá-la em uma frase.

## Opções Consideradas

1. **Remover plugins sobrepostos:** viola o princípio diretor acordado na consultoria (*não remover funcionalidades úteis, reduzir o esforço para encontrá-las*).
2. **⭐ Agrupar os 12 plugins em 5 seções por intenção de estudo (`StudyIntentGrouping`) mantendo filtros/testTags + adicionar ponte 1 toque `FSRS → Conversa` via `LexiCoreBridge`:**
   - Organiza visualmente os 12 módulos sem perder nenhum recurso nem quebrar testes E2E.
   - Fecha o loop comportamental *Memorizar → Produzir em Conversa* em 1 toque.

## Decisão

Adotar a **Opção 2**.

## Consequências

- **Positivas:** descoberta imediata por intenção (*Ler, Memorizar, Falar, Dialogar, Conectores*); continuidade natural pós-revisão FSRS; zero quebra de contratos.
- **Trade-offs:** pequeno aumento de altura vertical na lista do catálogo pelos cabeçalhos `LexiSectionHeader` (compensado pela clareza escaneável).
