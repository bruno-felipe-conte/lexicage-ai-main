#!/usr/bin/env bash
# Instalacao idempotente no Ubuntu ARM64 (VM.Standard.A1.Flex). Execute com sudo.
set -euo pipefail

if [[ "${EUID}" -ne 0 ]]; then
  echo "Execute com sudo." >&2
  exit 1
fi

SRC_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
APP_DIR=/opt/lexicage/app
VENV=/opt/lexicage/venv
ENV_FILE=/etc/lexicage/server.env
ASSETS=/var/www/lexicage-assets
VOICES=/var/lib/lexicage/voices

apt-get update
apt-get install -y python3-venv python3-pip rsync ufw curl debian-keyring debian-archive-keyring apt-transport-https gpg

id lexicage >/dev/null 2>&1 || useradd --system --home /opt/lexicage --shell /usr/sbin/nologin lexicage
mkdir -p "$APP_DIR" /etc/lexicage "$ASSETS"/{gguf,voices,plugins} "$VOICES"
rsync -a --exclude '.git' --exclude 'app' --exclude 'graphify-out' --exclude '*.db' \
  "$SRC_DIR/server.py" "$APP_DIR/"
mkdir -p "$APP_DIR/deploy/oracle"
cp "$SRC_DIR/deploy/oracle/sync_assets_catalog.py" "$APP_DIR/deploy/oracle/"

python3 -m venv "$VENV"
"$VENV/bin/pip" install --upgrade pip
"$VENV/bin/pip" install -r "$SRC_DIR/deploy/oracle/requirements-oracle.txt"

if [[ ! -f "$ENV_FILE" ]]; then
  cp "$SRC_DIR/deploy/oracle/env.oracle.example" "$ENV_FILE"
  for key in LEXICAGE_API_TOKEN LEXICAGE_TTS_API_TOKEN LEXICAGE_OLLAMA_TOKEN; do
    sed -i "s|^${key}=.*|${key}=$(openssl rand -hex 24)|" "$ENV_FILE"
  done
  echo "Tokens gerados em $ENV_FILE (leia com sudo; nao exibidos aqui)."
fi
chmod 600 "$ENV_FILE"
chown -R lexicage:lexicage "$APP_DIR" /var/lib/lexicage
chown -R lexicage:lexicage "$ASSETS"
chmod -R a+rX "$ASSETS"

if ! command -v ollama >/dev/null 2>&1; then
  curl -fsSL https://ollama.com/install.sh | sh
fi
mkdir -p /etc/systemd/system/ollama.service.d
cat >/etc/systemd/system/ollama.service.d/override.conf <<'EOF'
[Service]
Environment="OLLAMA_HOST=127.0.0.1:11434"
Environment="OLLAMA_NUM_PARALLEL=1"
Environment="OLLAMA_MAX_LOADED_MODELS=1"
EOF

if ! command -v caddy >/dev/null 2>&1; then
  curl -1sLf 'https://dl.cloudsmith.io/public/caddy/stable/gpg.key' | gpg --dearmor --yes -o /usr/share/keyrings/caddy-stable-archive-keyring.gpg
  curl -1sLf 'https://dl.cloudsmith.io/public/caddy/stable/debian.deb.txt' >/etc/apt/sources.list.d/caddy-stable.list
  apt-get update
  apt-get install -y caddy
fi
cp "$SRC_DIR/deploy/oracle/Caddyfile" /etc/caddy/Caddyfile
mkdir -p /etc/systemd/system/caddy.service.d
cat >/etc/systemd/system/caddy.service.d/env.conf <<'EOF'
[Service]
EnvironmentFile=/etc/lexicage/server.env
EOF

cp "$SRC_DIR/deploy/oracle/lexicage-server.service" /etc/systemd/system/lexicage-server.service

ufw allow 22/tcp
ufw allow 80/tcp
ufw allow 443/tcp
ufw --force enable

systemctl daemon-reload
systemctl enable --now ollama lexicage-server
systemctl restart ollama caddy lexicage-server

sudo -u lexicage "$VENV/bin/python" "$APP_DIR/deploy/oracle/sync_assets_catalog.py" "$ASSETS" || true
echo "Pronto. Falta: DNS apontando para a VM, vozes em $VOICES e liberar 80/443 na Security List da OCI."
