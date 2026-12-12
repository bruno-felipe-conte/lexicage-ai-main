# Plano Técnico — Etapa 27 (`E27`): LyricWordSync — Player Real de Áudio Local, Sincronia `.lrc`/JSON & Captura SRS

> **Requisitos Cobertos:** `RF-59`, `RF-60`, `RNF-22`, `RNF-23`, `RNF-24`, `RNF-25`  
> **Dependência:** `e26-fechada`  

## 1. Arquitetura & Contratos
- **Novo componente isolado:** `com.example.data.plugins.LyricSyncManager`
  - Parser polimórfico de letras: suporta formato `.lrc` padrão (`[mm:ss.xx] texto`), formato JSON `word_timestamps` do Whisper (`{"w":..., "t":...}` e `{"word":..., "start":...}`) e fallback linear.
  - Persistência leve de catálogo de faixas locais em `filesDir/lyrics/user_tracks.json` (`RNF-22`).
- **Player Real no `LyricWordSyncWorkspace.kt`:**
  - Instância de `MediaPlayer` gerenciada via `DisposableEffect` com liberação estrita (`release()`).
  - Importação SAF de áudio (`.mp3`, `.m4a`, `.ogg`) e de arquivos de legenda (`.lrc`, `.json`).
  - Toque na palavra ativa salto temporal no player (`seekTo`) e ação de 1 toque para capturar palavra para o SRS (`bridge.publishEvent`).
- **Graduação no Catálogo:**
  - `PluginRegistry.kt`: `PLUGIN_LYRIC_SYNC` graduado para `isExperimental = false`, `version = "2.0.0"` e suporte multi-idioma (`isCuratedItalianOnly = false`).

## 2. Tabela das 5 Fronteiras
| Fronteira | Definição na E27 |
| :--- | :--- |
| **Leitura** | Faixa de áudio via ContentResolver SAF + arquivo `.lrc`/JSON + faixas demo em memória. |
| **Tempo** | Player a 60fps sincronizado via `mediaPlayer.currentPosition` ou timer de alta precisão. |
| **Estado** | Biblioteca salva em `filesDir/lyrics/user_tracks.json`; zero Room migrations (`RNF-22`). |
| **Módulo** | Parser e persistência isolados em `LyricSyncManager` sem acoplamento a Compose. |
| **Ciclo** | `MediaPlayer.release()` garantido em `onDispose`; permissões SAF mantidas com segurança. |

## 3. Threat Model (STRIDE resumido)
- **Denial of Service / Crash por Recursos (DoS):** `MediaPlayer` é liberado sem leaks; arquivos de legenda com formatos corrompidos utilizam fallback gracioso sem crash.
- **Vazamento de Dados / Permissões:** URIs de áudio SAF locais não deixam o dispositivo.
