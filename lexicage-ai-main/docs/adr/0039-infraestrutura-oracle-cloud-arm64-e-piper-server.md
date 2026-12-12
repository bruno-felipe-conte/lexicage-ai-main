# ADR 0039 — Infraestrutura Oracle Cloud ARM64 e Piper no servidor

**Status:** Proposto

## Contexto
O LexiCage precisa hospedar LLM (Ollama), TTS e um espelho de ativos no Oracle Cloud Always Free (A1.Flex ARM64). O app Android proíbe tráfego em texto claro.

## Decisão
- `server.py` e Ollama escutam apenas em `127.0.0.1`; o Caddy termina TLS (Let's Encrypt) e faz proxy.
- `/v1` e `/ollama` exigem Bearer próprio no Caddy; `/api/ingest`, `/api/chat` e `/api/catalog` usam `LEXICAGE_API_TOKEN` opcional (retrocompatível quando vazio), comparado com `hmac.compare_digest`.
- Novo provedor `piper` em `/api/tts`: executável via `subprocess.run` sem shell, voz validada por regex e `is_relative_to` contra path traversal.
- `GET /api/catalog` serve `catalog.json` gerado por `deploy/oracle/sync_assets_catalog.py` (SHA-256, escrita atômica).

## Consequências
- Sem mudanças no app Android nesta decisão.
- Risco: 12 GB de RAM limitam o tamanho dos modelos; Ollama configurado com 1 modelo/1 requisição paralela.
- Rollback: parar `lexicage-server`, restaurar `server.py` anterior; a API continua compatível.
