# ADR 0006: Conectores Externos da Onda 2, Módulos de Áudio Avançado & Cache LRU de TTS

> **Status:** Aprovado  
> **Data:** 18/11/2026  
> **Contexto:** Etapa 3 (E3) do LexiCage AI — Ciclo PDCA  

---

## Contexto e Desafio

Na Etapa 2 (E2), refatoramos com sucesso a Loja e os 5 workspaces principais (Storie, FSRS, Shadowing, Vocabolario e Dialoghi) com a identidade Liquid Glass.  
No entanto, os plugins da **Onda 2** (Conectores Anki/Notion, Sincronizador Obsidian Vault, Karaokê & Sincronizador Lírico e Laboratório de Prosódia & Geminação) permaneciam embutidos diretamente no final do arquivo `PluginStoreScreen.kt` (fazendo o arquivo crescer para mais de 2.200 linhas) e utilizando componentes brutos (`Surface` quadrada, botões sem feedback tátil, sem menisco luminoso).

Adicionalmente, havia duas dívidas técnicas prioritárias registradas em `docs/05-buracos.md`:
1. **BUR-03**: Ausência de validação automatizada de contraste WCAG 2.2 AA nos 6 temas dinâmicos.
2. **BUR-04**: Falta de cache em disco para sintetização de voz TTS, causando re-renderização e latência desnecessária ao repetir pronúncias nos diálogos.

---

## Decisões Tomadas

1. **Modularização dos Workspaces da Onda 2:**
   - Extração de `AnkiNotionConnectorWorkspace.kt`, `ObsidianVaultSyncWorkspace.kt`, `LyricWordSyncWorkspace.kt` e `ShadowingProsodyLabWorkspace.kt` para arquivos dedicados dentro de `com.example.ui.screens.plugins.*`.
   - `PluginStoreScreen.kt` passa a atuar estritamente como Catálogo e Roteador de Plugins, consumindo as telas desacopladas.

2. **Adoção Unificada do Liquid Glass nos Conectores e Áudio:**
   - Utilização dos componentes canônicos `LexiSurfaceCard` (raio de 18dp a 24dp com menisco luminoso superior), `LexiSegmentedControl` em cápsula vítrea, `LexiActionButton` e `ContinuousAcousticWaveform` para prosódia.

3. **Automação de Contraste WCAG 2.2 AA (BUR-03):**
   - Criação de suíte de testes unitários `ThemeContrastAccessibilityTest.kt` validando a razão de luminância relativa nos 6 temas canônicos ($\ge 4.5:1$ para textos de leitura e $\ge 3:1$ para controles e bordas).

4. **Cache Local LRU para Áudio TTS (BUR-04):**
   - Implementação de `TtsAudioCache` em `com.example.data.audio.TtsAudioCache` com limite fixo de 20MB no diretório de cache do app (`context.cacheDir/audio_tts/`), garantindo resposta $< 100\,\text{ms}$ para frases já geradas.

5. **Privacidade e Sandboxing:**
   - Obsidian Vault utiliza estritamente o Storage Access Framework (SAF) sem solicitar permissão abrangente de armazenamento externo.
   - Webhooks Notion/Zapier são enviados via HTTPS seguro (OkHttp) com timeout de 10s.

---

## Consequências

- **Positivas:**
  - Código limpo e modular: `PluginStoreScreen.kt` reduz em mais de 1.000 linhas.
  - Experiência visual coesa e padronizada em todos os 12 plugins do app.
  - Desempenho de áudio aprimorado e conformidade contínua de acessibilidade garantida por testes automatizados.
- **Negativas / Mitigações:**
  - Criação de novos arquivos requer importações organizadas em `PluginStoreScreen.kt` e manutenção da suíte de testes de ponta a ponta (`AllTwelvePluginsEndToEndTest`).
