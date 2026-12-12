# ADR-0008: Motor FSRS-4.5 Real, Esquema Room v8 sem CASCADE Destrutivo e TextAnalyzer O(V) (Etapa 9)

- **Status:** Aprovado (em execução via `/auto-process`)
- **Data:** 23/11/2026
- **Decisores:** Produto & Engenharia (LexiCage AI)

---

## 1. Contexto e Problemas Identificados

Uma auditoria técnica profunda identificou 7 bugs de comportamento crítico, 10 problemas de qualidade de dados e 10 melhorias de arquitetura Compose/Room:

1. **SRS Desconectado do Tempo (`VocabularyRepository` & `LemaDao`):**
   - `confirmReviewSuccess`, `confirmReviewForgot` e `markMastered` apenas incrementavam `retentionState` sem acionar `FSRS.review()` nem atualizar `dueAt`, `stability`, `difficulty`, `repetitions` ou `lapses`.
   - `getDailyTargetSlots` ignorava `dueAt <= now`, fazendo revisões futuras aparecerem imediatamente.
2. **Erros Matemáticos em `FSRS.kt`:**
   - `nextRecallStability` somava `safeS + increment` em vez de multiplicar `safeS * (1.0 + growth)`.
   - `review()` checava `r == 1` antes de `card.reps == 0` e usava `stability * 0.5` em vez da equação oficial de lapso `nextForgetStability`.
   - `difficulty` e `stability` eram arredondados para 1 casa decimal ao persistir, acumulando erro numérico (*floating-point drift*).
3. **Banner de Revisão Pulando Palavras (`LexicoScreen.kt`):**
   - O uso de `activeReviewIndex++` sobre uma lista reativa que encolhe a cada item revisado saltava o elemento seguinte (`[A, B, C] -> [B, C]` com `index = 1` exibia `C` e pulava `B`).
4. **Escala de Estados Duplicada (`0..3` vs `0..5`):**
   - `Lema` e a UI usavam `0..3`, enquanto `VocabularyRepository` e `SpacedRepetitionEngine` avançavam até `5` e `exportAsAnkiCsv` tratava `4` e `5` como `"Novo"`.
5. **`OnConflictStrategy.REPLACE` + `FOREIGN KEY CASCADE` (`DocumentoDao.kt` & `Lema.kt`):**
   - `insertDocumento` com `REPLACE` executava `DELETE + INSERT` no SQLite, disparando `ON DELETE CASCADE` em `lemas` e apagando todo o histórico do documento ao salvar uma nova palavra do chat (`doc_chat_bonus`) ou recarregar `doc_default`.
6. **`processAndSaveText` Síncrono $O(V^2)$, Elisões Quebradas e `"termo: $baseLemma"`:**
   - Loop aninhado $O(V^2)$ na thread chamadora, `CoroutineScope(Dispatchers.IO)` sem `SupervisorJob`, apóstrofos convertidos em espaço (`dell'uomo -> dell`), `startsWith` agressivos (`faccia -> fare`, `vento -> venire`) e placeholder `"termo: $baseLemma"`.

---

## 2. Decisão

1. **Fórmula FSRS-4.5 Oficial e Escala Unificada `0..3` (`FSRS.kt` & `Lemma.kt`):**
   - Multiplicação `safeS * (1.0 + growth)` em `nextRecallStability`; implementação de `nextForgetStability(d, s, r)`; verificação `card.reps == 0` antes de `r == 1`; preservação da precisão `Double` completa no modelo/banco; agendamento de `dueAt` para o início do dia local (`04:00` local) quando `intervalDays >= 1` e `now + 10 min` quando `r == 1` (`AGAIN`).
   - Escala única `0..3` derivada de `reps` e `stability`:
     - `0` (`NEW`): `reps == 0`
     - `1` (`LEARNING`): `reps > 0 && stability < 3.0`
     - `2` (`CONSOLIDATED`): `reps > 0 && stability in 3.0..20.999`
     - `3` (`MASTERED`): `reps > 0 && stability >= 21.0`
2. **Migração Aditiva `MIGRATION_7_8` (Room v8) & `@Upsert` Seguro:**
   - `DocumentoDao`: substituir `REPLACE` por `IGNORE` + `@Update` (`upsertDocumento`), eliminando o gatilho acidental de `DELETE CASCADE`, e remover o `onDelete = ForeignKey.CASCADE` destrutivo na evolução das entidades.
   - `Lema`: adicionar `language`, `stability`, `difficulty`, `lastReviewAt`, `lapses`, `isFavorite`, `isDifficult` e índices `Index("dueAt")`, `Index("cefrRoom")`, `Index(value = ["language", "lema"])`.
   - Nova entidade `LemaOcorrencia` (`lema_ocorrencias`) vinculando `(documentoId, lemaId)` com `contagem`, `textShare` e `fraseExemplo`.
3. **Extração de `TextAnalyzer` Puro em $O(V)$ (`com.example.data.TextAnalyzer`):**
   - Tratamento de elisões italianas (`dell'`, `nell'`, `all'`, `l'`, `un'`, `d'`, `c'`, `sull'`, `quest'`), preservação das frases originais com pontuação/apóstrofos, stopwords completas, dicionário morfológico sem falsos `startsWith`, agrupamento `groupBy` em $O(V)$, filtro de binários/XML/PDF bruto e ausência total de `"termo: $baseLemma"`.
4. **Fila Reativa no Banner de Revisão & Modularização de `LexicoScreen.kt`:**
   - Fila sem índice (`reviewQueue.firstOrNull()`) com 3 botões FSRS (`Errei`, `Lembrei`, `Fácil`, $\ge 48\,\text{dp}$), `rememberSaveable` nos estados de UI e subcomponentes modulares.

---

## 3. Consequências

- **Positivas:** O progresso FSRS passa a refletir o tempo real e a matemática oficial do algoritmo; nenhuma reimportação ou palavra do chat apaga dados existentes; importações grandes rodam em $O(V)$ em `Dispatchers.Default` sem risco de ANR.
- **Compatibilidade:** `MIGRATION_7_8` é 100% aditiva, preservando todos os bancos Room v5, v6 e v7 existentes.
