# 12 — Apresentação do Produto (Guia para Estagiários e Clientes)

> **Referências cruzadas:** [00_INDICE_GERAL.md](00_INDICE_GERAL.md) · [01_IDENTIDADE_E_CONCEPCAO.md](01_IDENTIDADE_E_CONCEPCAO.md) · [10_DIAGNOSTICO_ATUAL.md](10_DIAGNOSTICO_ATUAL.md)

Este material traduz o funcionamento do **LexiCage AI** para dois públicos — um **novo colaborador/estagiário** e um **cliente/parceiro próximo** — com transparência total sobre o que já funciona hoje e o que ainda está em evolução.

---

### 1. O que é o aplicativo?
O **LexiCage AI** é um aplicativo Android para aprendizado acelerado de idiomas (com foco atual em **italiano**) que combina leitura de textos reais, repetição espaçada, prática manuscrita e um tutor de Inteligência Artificial que conversa respeitando exatamente o vocabulário que o aluno já domina.

### 2. Por que ele existe?
Apps tradicionais ensinam frases desconectadas da realidade do aluno, enquanto ler livros diretamente costuma ser frustrante pela quantidade de palavras raras. O LexiCage AI resolve isso filtrando os **20% de palavras que cobrem ~80% do texto (Pareto 80/20)** e garantindo que o aluno só "suba de nível" quando **realmente usa** a palavra em contexto real.

### 3. O que ele oferece hoje?
- **5 áreas principais na barra inferior:** **Léxico** (gestão de vocabulário), **Conversa** (tutor IA por texto e voz), **Escrita** (caderno manuscrito com rejeição de palma para caneta Stylus + transcrição OCR), **Ajustes** (IA na nuvem ou offline, 6 temas visuais) e **Plugins** (12 ferramentas especializadas de estudo e exportação).

### 4. Como funciona e como o usuário utiliza?
1. O usuário importa ou cola um texto (ou carrega a amostra literária *Il Gattopardo*) na aba **Léxico**.
2. O app calcula automaticamente as palavras prioritárias e cria uma **meta diária de 5 palavras** (`3` novas + `2` revisões).
3. Na aba **Conversa** ou **Escrita**, o aluno pratica usando essas palavras. Quando aplica uma palavra corretamente em **3 mensagens distribuídas em pelo menos 2 dias diferentes** (Regra 3+2), ela é marcada como **efetivamente aprendida**.
4. Nos **Plugins**, o aluno pode treinar flashcards FSRS-4.5, ler histórias bilíngues com áudio, treinar pronúncia/geminação ou exportar notas para **Anki**, **Notion** e **Obsidian**.

### 5. O que a Inteligência Artificial faz na prática?
- **No Chat:** Monta um contexto enxuto (~700 tokens) com o vocabulário aprendido, erros gramaticais recentes e termos do texto atual; responde em italiano natural, destaca no máximo 1 dica gramatical em português e avalia se o aluno usou bem os lemas da frase.
- **Na Escrita:** Transcreve caligrafia via Gemini Vision **sem corrigir erros ortográficos**, para que a análise pedagógica identifique exatamente onde o aluno errou.
- **Resiliência:** Funciona em cascata (Gemini $\rightarrow$ Groq/OpenAI $\rightarrow$ Ollama $\rightarrow$ Modelo Offline MediaPipe no aparelho $\rightarrow$ Fallback local).

### 6. Como as partes se comunicam e como foi construído?
- O app foi construído em **Kotlin + Jetpack Compose** (visual *Liquid Glass* com 6 temas e acessibilidade WCAG 2.2 AA), usando banco local **Room (SQLite)** para funcionar offline-first e um barramento interno (`LexiCoreBridge` / `LexiPluginEventBus`) que permite aos 12 plugins lerem e atualizarem o progresso do aluno em tempo real.

### 7. Capacidades Atuais vs. Limitações Transparentes (O que falta desenvolver)
- **O que está sólido e validado:** Toda a experiência offline-first de Léxico, Chat 3+2, Canvas com rejeição de palma/borracha inteligente, os 12 workspaces de plugins, cache de áudio TTS, design system e **81 testes automatizados** passando.
- **Limitações atuais que não devem ser omitidas:**
  - **PDFs binários:** O seletor de arquivos aceita `.pdf`, mas o app Android só extrai texto plano; PDFs binários dependem do servidor Python auxiliar (`server.py`), cuja rota `/api/ingest` ainda não está conectada ao app.
  - **Motor C++ `llama.cpp`:** Existe no repositório (`cpp/`), mas está desconectado do build; a IA offline real roda via **MediaPipe (`Gemma 3` / `Qwen3`)**.
  - **Streaming real de texto:** O parser de UI já suporta streaming, mas a rede ainda entrega a resposta do chat em lote único.
  - **Idiomas:** A interface permite selecionar vários idiomas, mas prompts e tabela de frequência ainda são voltados principalmente para **italiano**.
  - **Produção:** Falta criptografar chaves no armazenamento local (`EncryptedSharedPreferences`) e configurar assinatura de release de produção (Play Store).

### 8. Possibilidades Futuras
- Conectar a ingestão PDF/SpaCy do `server.py` (ou parser PDF nativo no Android); habilitar streaming SSE real no chat; expandir tabelas Zipf/prompts para espanhol, francês, alemão e inglês; publicar pipeline CI/CD e chave de assinatura de produção.
