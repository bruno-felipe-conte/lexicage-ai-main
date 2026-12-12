# ADR 0033 — Motor de Voz Híbrido Multi-Idioma (Online Multi-Provedor + Offline Piper Neural + Fallback Nativo)

- **Status:** Aceito para `/build` via `/auto-process` (Etapa 42 `E42`)
- **Data:** 28/11/2026
- **Requisitos:** `RF-87`, `RF-88`, `RF-89`, `RF-90`, `RF-91`, `RNF-34`

## Contexto
O usuário especificou um reprodutor/motor de voz híbrido de 3 camadas para substituir a síntese simples via `android.speech.tts.TextToSpeech` + `MediaPlayer`, adaptando-o à arquitetura do **LexiCage AI** (7 idiomas de estudo via `LanguagePresetRegistry`, modo offline/local-first com `LLMProvider.NATIVE` no mesmo dispositivo, segurança `usesCleartextTraffic="false"` e Liquid Glass Design System).

## Decisões Arquiteturais

1. **Arquitetura em 3 Camadas com Roteamento Zero-Latency (`HybridTtsRouter`):**
   - **Camada 1 — Online Multi-Provedor (`OnlineTtsEngine`, timeout 4,5s):**
     - **Opção A (Padrão):** Google Cloud TTS (`Chirp3-HD-*` sem `ssml`/`speakingRate`/`pitch` no payload e velocidade via `PlaybackParams.setSpeed` no player; `Neural2-*` com `speakingRate`).
     - **Opção B:** Azure AI Speech (`FranciscaNeural`, `AntonioNeural`, `ThalitaMultilingualNeural` em pt-BR + vozes equivalentes para it-IT/en-US/es-ES/fr-FR/de-DE/ja-JP) com escape XML obrigatório contra XML Injection.
     - **Opção C:** Gemini Native TTS (`gemini-2.5-flash-preview-tts`, vozes `Kore`, `Puck`, `Fenrir`, `stylePrompt` opcional) suportado via Backend Proxy (`POST /api/tts`) e também em modo BYOK direto com encapsulamento `audio/L16` → WAV RIFF.
   - **Camada 2 — Offline Neural Leve (`PiperOfflineEngine`):**
     - `k2-fsa/sherpa-onnx` rodando modelos VITS Piper (`pt_BR-faber-medium` ~60 MB e `it_IT-paola-medium` ~60 MB), carregado via `SherpaOnnxReflectiveRuntime` (aceitando `app/libs/sherpa-onnx*.aar` sem quebrar build nem R8 quando o AAR não estiver empacotado localmente) + interface `PiperNativeRuntime` testável.
     - Download sob demanda via `PiperModelDownloadWorker` (`WorkManager` foreground `dataSync`), pasta temporária `.downloading`, validação SHA-256 e renomeação atômica para `filesDir/tts_models/`.
     - Coexistência com LLM local: Lazy Load, `numThreads = 2`, auto-release (`release()`) após **60s** de inatividade e descarga imediata em `onTrimMemory(TRIM_MEMORY_RUNNING_LOW+)`.
   - **Camada 3 — Fallback de Emergência (`SystemTtsEngine`):**
     - `android.speech.tts.TextToSpeech` inicializado sob demanda, filtrando vozes pelo `Locale` ativo, ordenado por qualidade e priorizando vozes offline (`!isNetworkConnectionRequired`).

2. **Backend Proxy Unificado (`server.py` — `POST /api/tts`):**
   - Contrato JSON único retornando binário direto (`audio/ogg`, `audio/mpeg` ou `audio/wav`) com header `X-TTS-Provider`.
   - Chaves em variáveis de ambiente (`GOOGLE_CLOUD_TTS_TOKEN`, `AZURE_SPEECH_KEY`, `AZURE_SPEECH_REGION`, `GEMINI_API_KEY`), validação de texto (`1..1000` chars → `HTTP 400`), rate limit por cliente e suporte opcional a Bearer token (`LEXICAGE_TTS_API_TOKEN`).

3. **Pipeline de Baixa Latência & Gestão de Áudio:**
   - `SpeechFormatter` (remove Markdown/código/LaTeX + `escapeXmlForSsml`) + `SentenceStreamBuffer` (libera frase em `.`, `?`, `!`, `;`, `\n` apenas com `>= 25` caracteres, preservando abreviações como `Dr.`, `ex.`).
   - `TtsDiskCache`: LRU real em `cacheDir/tts_cache/` com chave SHA-256, gravação atômica `.tmp` e limite de `50 MB` (poda para `< 40 MB`).
   - `NetworkValidator`: `ConnectivityManager` com `NET_CAPABILITY_INTERNET` + `NET_CAPABILITY_VALIDATED` (salto em `0 ms` para Camada 2 quando offline).
   - `UnifiedAudioPlayer`: `Channel<QueuedAudio>(capacity = 2)` para prefetch de até 2 frases à frente, `MediaPlayer` com `PlaybackParams.setSpeed` + `AudioTrack` para PCM bruto, `AudioFocusRequest` (`AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`), `ACTION_AUDIO_BECOMING_NOISY` receiver e barge-in `stopAll()` (`< 100 ms`).

4. **Integração Segura & UX (`AjustesScreen` + `AdvancedSettingsScreen`):**
   - **Básico:** Card *Voz & Leitura* (Modo de Voz `Automático` / `Sempre Offline` / `Apenas Online`, slider `0.8x`–`1.5x`, download/remoção Piper, botão `"Testar Voz"`).
   - **Avançado (`AI_PROVIDERS`):** Card *Voz na Nuvem (TTS Híbrido)* (provedor Google/Azure/Gemini, seletor de voz por idioma, `stylePrompt` Gemini, URL do proxy validando `https://` + loopback dev em `network_security_config.xml`, token criptografado com `SecretCipher`, limpeza de cache 50 MB).

## Threat Model (STRIDE + MASVS)
- **Spoofing / Information Disclosure:** Nenhuma chave Google Cloud/Azure embutida no APK; token opcional do proxy cifrado via `SecretCipher` (`AES-256-GCM` Keystore) e campo protegido por `Modifier.lexiClarityMask()`.
- **Tampering / Injection:** Escape XML obrigatório no SSML Azure (`& < > " '`), validação SHA-256 no download do Piper e gravação atômica `.tmp` antes de promover ao cache/diretório final.
- **Denial of Service:** Limite estrito de `1000` caracteres e rate limit no `/api/tts`, teto de `50 MB` no `tts_cache`, `numThreads = 2` e TTL `60s` + `onTrimMemory` protegendo a RAM durante execução simultânea com LLM local.
