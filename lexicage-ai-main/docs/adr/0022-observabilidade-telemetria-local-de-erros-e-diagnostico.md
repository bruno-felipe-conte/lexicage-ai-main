# ADR 0022 — Observabilidade, Telemetria Local de Erros e Central de Diagnóstico

- **Data:** 25/11/2026
- **Status:** Proposta (Etapa 24)
- **Etapa:** E24

## Contexto
O aplicativo possui 179 blocos `catch` / `runCatching` distribuídos em 33 arquivos (LLM Cloud, LiteRT-LM/GGUF JNI, Speech/TTS/STT, Digital Ink OCR, PDF, Room, Keystore e Plugins). Muitos desses blocos engolem exceções silenciosamente (`catch (_: Exception)` ou `runCatching` sem `.onFailure`) ou exibem apenas mensagens genéricas na UI, dificultando identificar a causa exata quando ocorre uma falha em dispositivo real sem `adb logcat`.

## Opções Consideradas
1. **Apenas adicionar `Log.e` para o Logcat do Android**: insuficiente quando o erro ocorre no celular do usuário longe do computador ou quando o buffer do Logcat rotaciona.
2. **Integrar SDK externo de crash reporting na nuvem (Firebase Crashlytics / Sentry)**: viola a diretriz de operação 100% autônoma/offline e privacidade local sem telemetria externa não solicitada.
3. ⭐ **Central de Diagnóstico 100% Local (`AppErrorReporter`) com persistência rotativa, redação automática de segredos, captura pós-crash e inspeção/cópia na UI (`Ajustes > Dados` + modais inline)**: permite descobrir a causa exata de qualquer erro ou crash diretamente na tela do app e copiar o relatório sanitizado com 1 toque.

## Decisão
Adotar a **Opção 3**:
1. Criar `AppErrorReporter` em `com.example.data.diagnostics` com ring buffer em memória (100 eventos), persistência rotativa em `filesDir/diagnostics/error_log.jsonl` (teto de 256 KB) e captura síncrona de crashes fatais em `last_crash.json` via `Thread.UncaughtExceptionHandler`.
2. Sanitizar obrigatoriamente todas as mensagens e stacktraces via `SensitiveDataRedactor` (removendo chaves `AIza...`, `sk-...`, `gsk_...`, tokens `Bearer` e parâmetros `key=`).
3. Garantir que `CancellationException` seja sempre relançada sem ser registrada como falha.
4. Expor os erros tanto inline onde ocorrem (com código `[ERR-DOMINIO-CAUSA]` e botão `"Ver Causa"` $\ge 48\,\text{dp}$) quanto na Central de Diagnóstico em `Ajustes > Dados` com botão **"Copiar Relatório de Diagnóstico"**.

## Consequências
- **Positivas:** Qualquer falha em LLM, áudio, OCR, banco, PDF ou plugin passa a ter código rastreável, causa-raiz explícita, stacktrace sanitizado e exportação imediata para área de transferência.
- **Limitações:** Retém os últimos 100 eventos / 256 KB localmente para proteger memória e disco.
