# 13 — Glossário Técnico

- **Gaiola Léxica (*Lexical Cage*):** Técnica de engenharia de prompt (`ContextPackBuilder`) que restringe o vocabulário utilizado pelo tutor de IA ao conjunto de palavras já aprendidas pelo aluno somado aos termos do documento ativo e raras palavras bônus (*i+1*).
- **Regra 3+2 (Aprendizado Efetivo):** Critério de promoção de vocabulário implementado em `ChatRepository`/`UsageEvaluator`, segundo o qual um lema só é considerado efetivamente aprendido após **3 usos coerentes em pelo menos 2 dias civis distintos**.
- **Ciclo de Retenção 3+2 (`SpacedRepetitionEngine`):** Escala de estágios `0..5` (0: Nova; 1–3: Revisões 1, 2 e 3; 4–5: Consolidações 1 e 2/Dominada) combinada à meta diária de **5 slots** (até 2 revisões + 3 novas palavras).
- **Cobertura Pareto (80/20):** Métrica que calcula a porcentagem do texto dominada pelo aluno em duas camadas: *Cobertura Sólida* (estágios $\ge 2$) e *Cobertura Hoje* (estágio `1`).
- **FSRS-4.5 (*Free Spaced Repetition Scheduler*):** Algoritmo matemático de repetição espaçada baseado em estabilidade ($S$), dificuldade ($D$) e recuperabilidade ($R$) implementado em `FSRS.kt`.
- **Liquid Glass:** Metáfora visual oficial do LexiCage AI (*Cilindro Translúcido com Água Dentro*), caracterizada por superfícies translúcidas (`surfaceTranslucent`), bordas volumétricas e reflexo especular superior (*menisco d'água*).
- **Modo Caneta Exclusiva (*Palm Rejection*):** Filtro de entrada no `DrawingCanvas` que ignora toques de 1 dedo/palma dentro da área do papel enquanto preserva botões da barra e gestos de 2 dedos.
- **Stroke Eraser:** Borracha geométrica (`isPointNearStroke`) que remove apenas o traço específico tocado pelo usuário, sem apagar todo o desenho.
- **ContextPack:** Estrutura compacta (~700 tokens) montada antes de cada turno do chat com amostra de até 35 lemas aprendidos, 20 lemas do documento, 3 regras de erro frequente e últimas 4 mensagens.
- **LexiCoreBridge / LexiPluginEventBus:** Ponte reativa (`StateFlow` + `SharedFlow`) que desacopla os 12 workspaces de plugins do núcleo Room/TTS/FSRS.
- **`.litertlm` vs. `.gguf`:** Formatos de modelos locais de IA; `.litertlm` é consumido ativamente pelo **MediaPipe `LlmInference`** em `NativeLlmManager`, enquanto `.gguf` refere-se ao motor C++ `llama.cpp` presente em `cpp/` mas desconectado do build.
