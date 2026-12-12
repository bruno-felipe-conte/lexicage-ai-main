# ADR-0023: OCR 100% Offline com ML Kit Digital Ink Recognition e Download Sob Demanda

- **Data:** 2026-11-25
- **Status:** Aceita
- **Etapa:** Etapa 24 (`e24-fechada`)
- **Requisitos Vinculados:** `RF-53`, `RF-54`, `RNF-22`, `RNF-24`, `RNF-25`

## Contexto
O LexiCage AI possui um laboratório de caligrafia (`WritingLabScreen` com `DrawingCanvas`), onde os usuários praticam escrita manuscrita no idioma-alvo da sessão. Anteriormente, a conversão de caligrafia em texto dependia exclusivamente da API em nuvem Gemini Vision (`gemini-1.5-flash`), o que impedia o funcionamento em modo avião ou quando configurado para o provedor local `NATIVE` sem fallback para nuvem. Além disso, embutir modelos de reconhecimento para múltiplos idiomas inflaria o download inicial do aplicativo na Google Play Store.

## Decisão
1. **Adoção do Google ML Kit Digital Ink Recognition (`com.google.mlkit:digital-ink-recognition:19.0.0`):**
   - Reconhecimento vetorial em tempo real on-device a partir de coordenadas $(x, y)$ e timestamps relativos de toque/caneta.
   - Modelo isolado atrás da interface e slot de arquitetura `OfflineHandwritingRecognizer`, desacoplando a UI do SDK Google.
2. **Captura Monotônica de Timestamps em `CanvasStroke`:**
   - Adicionado campo retrocompatível `timestamps: List<Long> = emptyList()` em `CanvasStroke`, capturando `change.uptimeMillis` durante os eventos de ponteiro no `DrawingCanvas`.
   - Normalização monotônica de tempo garantida para compatibilidade rigorosa com o construtor do `Ink.Point`.
3. **Download Sob Demanda por Idioma Ativo (~20 MB):**
   - Gerenciado via `RemoteModelManager.getInstance().download(model, conditions)` com `DownloadConditions.Builder().build()`.
   - Mapeamento determinístico dos 7 idiomas de `LanguagePresetRegistry` para tags BCP-47 aceitas pelo identificador do Digital Ink (`DigitalInkLanguageMapper`).
   - O APK inicial permanece enxuto; apenas os modelos dos idiomas estudados são baixados quando solicitado pelo usuário.
4. **Resiliência e Zero Migrations de Banco (`RNF-22`):**
   - Status do modelo exposto via `StateFlow<OfflineOcrModelState>` em memória no `WritingLabViewModel`.
   - Se a transcrição na nuvem falhar por falta de conectividade e o modelo local estiver pronto, o sistema aciona fallback automático para o motor offline.
   - Qualquer falha é tipada e redigida de segredos via `AppErrorReporter` (`ERR-OCR-TRANSCRIBE`).
5. **Conformidade de UI / Liquid Glass (`RNF-24`):**
   - Botão de download de modelo no `DrawingCanvas` respeita área de toque $\ge 48\,\text{dp}$ (`minHeight = 48.dp`) com feedback visual de carregamento (`CircularProgressIndicator`).

## Consequências
- Escrita manuscrita pode ser convertida para texto com 0% de dependência de servidores externos no modo `NATIVE`.
- O módulo é 100% testado de forma desacoplada via `OfflineDigitalInkOcrE24Test` utilizando mock do slot `OfflineHandwritingRecognizer`.
- Zero migrations em Room SQLite.
