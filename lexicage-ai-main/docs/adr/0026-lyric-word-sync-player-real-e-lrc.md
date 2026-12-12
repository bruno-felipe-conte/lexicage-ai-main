# ADR-0026: LyricWordSync — Player Real de Áudio Local, Parser .LRC/JSON e Captura SRS

- **Data:** 2026-11-25
- **Status:** Aceita
- **Etapa:** Etapa 27 (`e27-fechada`)
- **Requisitos Vinculados:** `RF-59`, `RF-60`, `RNF-22`, `RNF-23`, `RNF-24`, `RNF-25`

## Contexto
O plugin de imersão auditiva `study_lyric_sync` foi introduzido na Onda 2 em estado experimental (`isExperimental = true`), com amostras embutidas de frases e reprodução simulada via TTS. Para a versão `v2.0.0`, os usuários necessitam de um reprodutor de áudio real (`MediaPlayer`) capaz de carregar músicas e gravações locais (`.mp3`, `.m4a`, `.ogg`) via Storage Access Framework (SAF), com suporte a legendas sincronizadas palavra a palavra em formato `.lrc` ou JSON `word_timestamps` (gerados por motores como Whisper) e captura de vocabulário para o ciclo SRS com 1 toque.

## Decisão
1. **Gerenciador Desacoplado `LyricSyncManager` (`com.example.data.plugins`):**
   - Fornece parser polimórfico `parseLyrics` capaz de processar automaticamente arquivos `.lrc` padrão (`[mm:ss.xx] texto`), JSON de segmentos com palavras do Whisper e matrizes simples `{"w":..., "t":...}`.
   - Gerencia a persistência da biblioteca de faixas do usuário em `filesDir/user_lyric_tracks.json` com serialização JSON leve sem migrações Room (`RNF-22`).
2. **Player Real de Áudio no `LyricWordSyncWorkspace`:**
   - Integra `MediaPlayer` com gestão de ciclo de vida atrelada a `DisposableEffect`, garantindo `player.release()` imediato ao sair da tela.
   - Sincronização em tempo real da barra de progresso e realce de palavras ativas.
   - Permite saltar no áudio (`seekTo`) ao tocar em qualquer palavra da letra.
3. **Captura em 1 Toque para o SRS (`RF-60`):**
   - Tocar em qualquer palavra durante a audição dispara evento `LexiPluginEvent.OnVaultSyncRequested("SRS_CAPTURED_WORD", 1)` e notifica o usuário, facilitando o aprendizado contextual imersivo.
4. **Graduação no Catálogo:**
   - `PLUGIN_LYRIC_SYNC` é graduado para a versão estável `"2.0.0"` (`isExperimental = false`) e passa a suportar todos os idiomas (`isCuratedItalianOnly = false`).

## Consequências
- Os usuários podem praticar shadowing e cloze auditivo com suas próprias músicas e podcasts.
- Todo o fluxo de reprodução de áudio é testado de forma desacoplada via `LyricWordSyncE27Test`.
- Zero migrations em Room.
