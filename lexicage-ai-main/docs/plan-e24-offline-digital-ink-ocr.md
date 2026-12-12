# Plano Técnico — Etapa 24 (`E24`): OCR 100% Offline via ML Kit Digital Ink Recognition

> **Requisitos Cobertos:** `RF-53`, `RF-54`, `RNF-22`, `RNF-24`, `RNF-25`  
> **Dependência:** `e23-fechada` (`v1.9.0`)  
> **Artefato Oficial Confirmado:** `com.google.mlkit:digital-ink-recognition:19.0.0` (`minSdk >= 23`; projeto usa `minSdk = 24`)

## 1. Arquitetura & Contratos
- **Novo pacote isolado:** `com.example.data.ocr`
  - `OfflineOcrModelState` (`@Immutable` enum: `Unknown`, `NotDownloaded`, `Downloading`, `Ready`, `Error`).
  - `OfflineHandwritingRecognizer` (interface — slot aberto para futuros motores locais).
  - `DigitalInkLanguageMapper` (mapeamento determinístico dos 7 idiomas de `LanguagePresetRegistry` → BCP-47 Digital Ink).
  - `MlKitDigitalInkRecognizer` (implementação oficial ML Kit Digital Ink `19.0.0` com `suspendCancellableCoroutine` e `recognizer.close()` garantido).
- **Extensão retrocompatível:**
  - `CanvasStroke(..., val timestamps: List<Long> = emptyList())` em `DrawingCanvas.kt`.
  - `WritingLabViewModel.runHandwritingOcr(base64Image, config, targetLanguageCode = "it", onTranscribed = null)` roteia para `offlineRecognizer` quando `NATIVE && !allowCloudFallbackInNative`, e faz fallback local automático quando a nuvem falhar e o modelo offline estiver pronto.

## 2. Tabela das 5 Fronteiras
| Fronteira | Definição na E24 |
| :--- | :--- |
| **Leitura** | Traços vetoriais `List<CanvasStroke>` em memória + status do modelo no `RemoteModelManager` local. |
| **Tempo** | Download sob demanda assíncrono em `viewModelScope`; reconhecimento local < 500 ms; `timestamps` monotônicos por ponto. |
| **Estado** | `StateFlow<OfflineOcrModelState>` no `WritingLabViewModel`; nenhum estado persistido em Room (`RNF-22`). |
| **Módulo** | `com.example.data.ocr` não depende de UI nem de Room; apenas `WritingLabViewModel` e `WritingLabScreen` consomem a interface. |
| **Ciclo** | `DigitalInkRecognizer.close()` em `finally`; sem leaks em rotação ou saída da tela. |

## 3. Threat Model (STRIDE resumido)
- **Privacidade / Vazamento (Information Disclosure):** No modo `NATIVE && !allowCloudFallbackInNative`, nenhum bitmap/traço sai do dispositivo; reconhecimento roda 100% on-device.
- **Negação de Serviço (DoS):** Traços vazios ou excessivamente longos são validados antes de construir `Ink`; falhas de Play Services/rede no download retornam `Result.failure` sem crash.

## 4. Tarefas de Implementação
1. Adicionar `com.google.mlkit:digital-ink-recognition:19.0.0` em `gradle/libs.versions.toml` e `app/build.gradle.kts`.
2. Criar `app/src/main/java/com/example/data/ocr/OfflineDigitalInkOcrService.kt`.
3. Atualizar `DrawingCanvas.kt` (timestamps por ponto + suporte a `offlineOcrModelState` / `button_download_offline_ocr_model` ≥ `48dp`).
4. Integrar em `WritingLabViewModel.kt`, `WritingLabScreen.kt` e `MainActivity.kt`.
5. Criar `app/src/test/java/com/example/OfflineDigitalInkOcrE24Test.kt` e validar `/check` + `/act` (`e24-fechada`).
