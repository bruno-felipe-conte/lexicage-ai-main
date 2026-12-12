# Deploy LexiCage AI na Oracle Cloud Always Free (ARM64)

Guia para hospedar `server.py` (spaCy + TTS Piper), Ollama e um espelho HTTPS de modelos/vozes/plugins.

## 1. Criar a VM
1. Console OCI → Compute → Create instance.
2. Imagem **Ubuntu 22.04/24.04 (aarch64)**, shape **VM.Standard.A1.Flex** (até 2 OCPUs / 12 GB no Always Free, conforme limites vigentes na sua região; confira em docs.oracle.com).
3. Boot/Block Volume até 200 GB no total. Salve a chave SSH.
4. VCN → Security List: libere ingress TCP **80** e **443** (22 já vem liberada).

## 2. Domínio com HTTPS
O app Android só aceita `https://`. Crie um subdomínio gratuito (ex.: DuckDNS) apontando para o IP público da VM. O Caddy emite o certificado Let's Encrypt sozinho.

## 3. Instalar
```bash
ssh ubuntu@IP_DA_VM
git clone <seu-repo> lexicage && cd lexicage
sudo bash deploy/oracle/install_oracle_arm64.sh
sudo nano /etc/lexicage/server.env   # ajuste LEXICAGE_DOMAIN
sudo systemctl restart caddy lexicage-server
```
Tokens (`LEXICAGE_API_TOKEN`, `LEXICAGE_TTS_API_TOKEN`, `LEXICAGE_OLLAMA_TOKEN`) são gerados em `/etc/lexicage/server.env` (modo 600). Nunca os commite.

## 4. Modelos LLM (Ollama)
```bash
ollama pull qwen2.5:3b     # exemplo; em 12 GB prefira modelos ≤ 7B quantizados
```
Endpoint no app: `https://SEU_DOMINIO/v1` com `Authorization: Bearer <LEXICAGE_OLLAMA_TOKEN>`. O Ollama escuta só em `127.0.0.1`.

## 5. Vozes Piper (TTS)
Baixe pares `.onnx` + `.onnx.json` das vozes Piper (repositório `rhasspy/piper-voices` no Hugging Face) para `/var/lib/lexicage/voices/`, por exemplo `pt_BR-faber-medium`. Teste:
```bash
curl -X POST https://SEU_DOMINIO/api/tts -H "Authorization: Bearer $TTS_TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"provider":"piper","text":"Olá","locale":"pt-BR"}' -o teste.wav
```

## 6. Espelho de arquivos
Coloque GGUFs em `/var/www/lexicage-assets/gguf/`, vozes em `voices/` e JSONs de plugins em `plugins/`. Atualize o catálogo:
```bash
sudo -u lexicage /opt/lexicage/venv/bin/python /opt/lexicage/app/deploy/oracle/sync_assets_catalog.py
```
Consulte `GET /api/catalog` e baixe via `https://SEU_DOMINIO/assets/...`. Observação: os plugins do app são código dentro do APK; o servidor hospeda apenas conteúdo/catálogos.

## 7. Verificação
`curl https://SEU_DOMINIO/api/health` → `piper_ready`, `assets_catalog_ready`, `auth_enforced`.
