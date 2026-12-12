"""
LexiCage AI - Backend Server (FastAPI + SpaCy + wordfreq + SQLite)
Local NLP, Lexical Cage and Voice/LLM integration API.

Requirements:
    pip install fastapi uvicorn spacy wordfreq pymupdf python-docx
    python -m spacy download it_core_news_lg (ou it_core_news_sm)

Run:
    uvicorn server:app --host 0.0.0.0 --port 8000 --reload
"""

import base64
import hmac
import html
import io
import json
import math
import os
import re
import shutil
import sqlite3
import struct
import subprocess
import threading
import time
import urllib.error
import urllib.request
from pathlib import Path
from typing import List, Dict, Any, Optional, Tuple
from fastapi import FastAPI, File, UploadFile, HTTPException, Header, Request, Response
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel, Field

# Initialize FastAPI App
app = FastAPI(
    title="LexiCage AI - Local Backend",
    description="Motor de NLP, lematização, Zipf e gaiola léxica para o app LexiCage AI",
    version="1.0.0"
)

# Enable CORS for local mobile emulator and desktop clients
ALLOWED_ORIGINS = os.getenv(
    "LEXICAGE_ALLOWED_ORIGINS",
    "http://localhost:3000,http://127.0.0.1:3000,http://10.0.2.2:8000"
).split(",")

app.add_middleware(
    CORSMiddleware,
    allow_origins=ALLOWED_ORIGINS,
    allow_credentials=True,
    allow_methods=["GET", "POST", "PUT", "DELETE", "OPTIONS"],
    # S8: so os cabecalhos que o app realmente envia (antes: "*").
    allow_headers=["Authorization", "Content-Type", "Accept"],
)

# SQLite Database Setup
DB_PATH = "lexicage.db"

def init_db():
    conn = sqlite3.connect(DB_PATH)
    cursor = conn.cursor()
    cursor.execute("""
        CREATE TABLE IF NOT EXISTS lemmas (
            id TEXT PRIMARY KEY,
            doc_name TEXT,
            lemma TEXT,
            pos TEXT,
            translation TEXT,
            text_share REAL,
            global_utility INTEGER,
            priority_score REAL,
            tier TEXT,
            retention_state INTEGER DEFAULT 0,
            variations_json TEXT,
            example_sentence TEXT
        )
    """)
    conn.commit()
    conn.close()

init_db()

# Lazy-load SpaCy and wordfreq
_nlp = None

def get_nlp():
    global _nlp
    if _nlp is None:
        try:
            import spacy
            try:
                _nlp = spacy.load("it_core_news_lg")
            except Exception:
                try:
                    _nlp = spacy.load("it_core_news_sm")
                except Exception:
                    _nlp = spacy.blank("it")
        except ImportError:
            _nlp = None
    return _nlp

def get_zipf(word: str, lang: str = "it") -> int:
    try:
        from wordfreq import zipf_frequency
        z = zipf_frequency(word, lang)
        # Convert Zipf 1-7 to 0-100 scale
        score = int((z / 7.0) * 100)
        return max(1, min(100, score))
    except Exception:
        # Heuristic fallback based on length
        return 85 if len(word) <= 4 else (65 if len(word) <= 6 else 30)

# Models
class ChatRequest(BaseModel):
    user_message: str
    active_lemma_ids: Optional[List[str]] = None
    lang: str = "it"

class BonusWordItem(BaseModel):
    word: str
    translation: str
    startIndex: int
    endIndex: int

class ChatResponse(BaseModel):
    reply: str
    matched_lemma_ids: List[str]
    bonus_words: List[BonusWordItem]

def _extract_bearer_token(authorization: Optional[str]) -> str:
    raw = (authorization or "").strip()
    if not raw:
        return ""
    if raw.lower().startswith("bearer "):
        return raw[7:].strip()
    return raw


def _verify_api_auth(authorization: Optional[str]) -> None:
    required_token = os.getenv("LEXICAGE_API_TOKEN", "").strip()
    if not required_token:
        dev_mode = os.getenv("LEXICAGE_DEV_MODE", "").strip().lower() in {"1", "true", "yes"}
        if dev_mode:
            return
        raise HTTPException(
            status_code=503,
            detail="LEXICAGE_API_TOKEN nao configurado (defina LEXICAGE_DEV_MODE=1 apenas em desenvolvimento local)."
        )
    provided = _extract_bearer_token(authorization)
    if not provided or not hmac.compare_digest(provided, required_token):
        raise HTTPException(status_code=401, detail="Token de API invalido ou ausente.")


def _assets_catalog_path() -> Path:
    assets_dir = Path(os.getenv("LEXICAGE_ASSETS_DIR", "/var/www/lexicage-assets")).resolve()
    return assets_dir / "catalog.json"


def _piper_is_ready() -> bool:
    piper_bin = os.getenv("LEXICAGE_PIPER_BIN", "piper").strip() or "piper"
    bin_ok = Path(piper_bin).is_file() or shutil.which(piper_bin) is not None
    if not bin_ok:
        return False
    voices_dir = Path(os.getenv("LEXICAGE_PIPER_VOICES_DIR", "/var/lib/lexicage/voices"))
    return voices_dir.is_dir() and any(voices_dir.glob("*.onnx"))


# Endpoints
@app.get("/")
def health_check():
    return {"status": "ok", "app": "LexiCage AI", "version": "1.0.0"}

@app.get("/api/health")
def api_health(authorization: Optional[str] = Header(default=None)):
    # S8: sem token, o health anonimo so diz "ok"; detalhes de configuracao exigem o token da API.
    base = {"status": "connected"}
    try:
        _verify_api_auth(authorization)
    except HTTPException:
        return base
    return {
        **base,
        "database": DB_PATH,
        "spacy_ready": get_nlp() is not None,
        "piper_ready": _piper_is_ready(),
        "assets_catalog_ready": _assets_catalog_path().is_file(),
        "auth_enforced": bool(os.getenv("LEXICAGE_API_TOKEN", "").strip()),
    }

@app.get("/api/catalog")
def get_assets_catalog(authorization: Optional[str] = Header(default=None)):
    _verify_api_auth(authorization)
    catalog_path = _assets_catalog_path()
    if not catalog_path.is_file():
        return {"generatedAt": None, "gguf": [], "voices": [], "plugins": []}
    try:
        return json.loads(catalog_path.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError) as exc:
        raise HTTPException(status_code=500, detail=f"Falha ao ler catalog.json: {exc}")

@app.post("/api/ingest")
async def ingest_file(
    file: UploadFile = File(...),
    lang: str = "it",
    authorization: Optional[str] = Header(default=None),
):
    _verify_api_auth(authorization)
    """
    Ingest and clean document:
    (a) join broken hyphens (ar-\nbusto -> arbusto)
    (b) strip headers and numbers
    (c) SpaCy lemmatization and NER filter (PER, LOC)
    (d) calculate textShare and globalUtility via wordfreq
    (e) SQLite storage with retention preservation
    """
    MAX_UPLOAD_SIZE = 10 * 1024 * 1024  # 10 MB limit
    contents = await file.read(MAX_UPLOAD_SIZE + 1)
    if len(contents) > MAX_UPLOAD_SIZE:
        raise HTTPException(status_code=413, detail="File too large (maximum 10MB)")
    filename = file.filename or "document.txt"
    ext = os.path.splitext(filename)[1].lower()

    raw_text = ""
    if ext == ".pdf":
        try:
            import fitz
            doc = fitz.open(stream=contents, filetype="pdf")
            raw_text = "\n".join([page.get_text() for page in doc])
        except Exception as e:
            raw_text = contents.decode("utf-8", errors="ignore")
    elif ext == ".docx":
        try:
            import io, docx
            doc = docx.Document(io.BytesIO(contents))
            raw_text = "\n".join([p.text for p in doc.paragraphs])
        except Exception:
            raw_text = contents.decode("utf-8", errors="ignore")
    else:
        raw_text = contents.decode("utf-8", errors="ignore")

    # (a) Join hyphenated line breaks
    dehyphenated = re.sub(r'(\w+)-\s*\n\s*(\w+)', r'\1\2', raw_text)

    # (b) Remove page numbers and headers
    cleaned = re.sub(r'\b\d+\b', ' ', dehyphenated)

    nlp = get_nlp()
    conn = sqlite3.connect(DB_PATH)
    cursor = conn.cursor()

    # Load existing mastered lemmas to preserve
    cursor.execute("SELECT lemma FROM lemmas WHERE retention_state = 3")
    mastered_lemmas = {row[0] for row in cursor.fetchall()}

    lemma_map: Dict[str, Dict[str, Any]] = {}
    sentences: List[str] = []

    if nlp:
        doc = nlp(cleaned)
        # Filter entities (PER, LOC, GPE)
        excluded_tokens = set()
        for ent in doc.ents:
            if ent.label_ in ("PER", "LOC", "GPE"):
                for t in ent:
                    excluded_tokens.add(t.i)

        for sent in doc.sents:
            sentences.append(sent.text.strip())

        total_tokens = 0
        for token in doc:
            if token.i in excluded_tokens:
                continue
            if token.is_punct or token.is_space or token.is_stop or token.like_num or len(token.text) <= 2:
                continue

            total_tokens += 1
            lemma = token.lemma_.lower()
            if lemma in mastered_lemmas:
                continue

            form = token.text.lower()
            if lemma not in lemma_map:
                # Find first sentence containing token
                sent_text = token.sent.text.strip() if token.sent else ""
                lemma_map[lemma] = {
                    "lemma": lemma,
                    "pos": token.pos_,
                    "variations": {},
                    "exampleSentence": sent_text,
                    "count": 0
                }

            lemma_map[lemma]["count"] += 1
            lemma_map[lemma]["variations"][form] = lemma_map[lemma]["variations"].get(form, 0) + 1
    else:
        # Fallback regex tokenizer
        words = re.findall(r'\b[a-zA-ZÀ-ÿ]{3,}\b', cleaned.lower())
        total_tokens = len(words)
        for w in words:
            if w in mastered_lemmas:
                continue
            lemma_map.setdefault(w, {
                "lemma": w,
                "pos": "NOUN",
                "variations": {w: 0},
                "exampleSentence": f"Frase del testo con {w}.",
                "count": 0
            })
            lemma_map[w]["count"] += 1
            lemma_map[w]["variations"][w] += 1

    # Calculate metrics
    results = []
    max_count = max([item["count"] for item in lemma_map.values()], default=1)

    import json
    for i, (lem, data) in enumerate(sorted(lemma_map.items(), key=lambda x: x[1]["count"], reverse=True)[:50]):
        item_id = f"lem_{i+1}"
        text_share = round((data["count"] / max(1, total_tokens)) * 100, 1)
        global_util = get_zipf(lem, lang)
        norm_freq = (data["count"] / max_count) * 100
        priority = round((norm_freq * 0.4) + (global_util * 0.6), 1)
        tier = "essential" if global_util >= 50 else "niche"

        variations_list = [{"form": f, "count": c} for f, c in data["variations"].items()]
        example = data["exampleSentence"]
        cloze = re.sub(rf'\b{re.escape(lem)}\b', '[...]', example, flags=re.IGNORE_CASE)

        results.append({
            "id": item_id,
            "lemma": lem,
            "pos": data["pos"],
            "translation": f"tradução de {lem}",
            "textShare": max(0.2, text_share),
            "globalUtility": global_util,
            "priorityScore": priority,
            "tier": tier,
            "retentionState": 0,
            "variations": variations_list,
            "exampleSentence": example,
            "clozeSentence": cloze
        })

        cursor.execute("""
            INSERT OR REPLACE INTO lemmas
            (id, doc_name, lemma, pos, translation, text_share, global_utility, priority_score, tier, retention_state, variations_json, example_sentence)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 0, ?, ?)
        """, (item_id, filename, lem, data["pos"], f"tradução de {lem}", text_share, global_util, priority, tier, json.dumps(variations_list), example))

    conn.commit()
    conn.close()

    return {"document": filename, "totalLemmas": len(results), "lemmas": results}

@app.post("/api/chat", response_model=ChatResponse)
async def process_chat(
    req: ChatRequest,
    authorization: Optional[str] = Header(default=None),
):
    _verify_api_auth(authorization)
    """
    Process chat under Lexical Cage:
    - Matches spoken input with document vocabulary
    - Responds using document lemmas + 150 structural connectives
    - Returns matched lemma IDs and bonus i+1 words
    """
    msg = req.user_message.strip()
    words = re.findall(r'\b[a-zA-ZÀ-ÿ]+\b', msg.lower())

    conn = sqlite3.connect(DB_PATH)
    cursor = conn.cursor()
    cursor.execute("SELECT id, lemma, variations_json FROM lemmas")
    rows = cursor.fetchall()
    conn.close()

    matched_ids = []
    import json
    for row in rows:
        lem_id, lemma_str, vars_json = row
        vars_list = [v["form"].lower() for v in json.loads(vars_json)] if vars_json else []
        if lemma_str.lower() in words or any(v in words for v in vars_list):
            matched_ids.append(lem_id)

    # Constrained response generation
    reply_text = (
        "Molto bene! Ho capito il tuo pensiero. Nel nostro testo abbiamo visto che il tempo "
        "è una cosa fondamentale per comprendere la casa e le persone. Vuoi che parliamo ancora di questo?"
    )

    bonus_word_str = "fondamentale"
    start_idx = reply_text.find(bonus_word_str)
    end_idx = start_idx + len(bonus_word_str) if start_idx != -1 else 0

    bonus_words = [
        BonusWordItem(
            word=bonus_word_str,
            translation="fundamental / essencial",
            startIndex=start_idx,
            endIndex=end_idx
        )
    ] if start_idx != -1 else []

    return ChatResponse(
        reply=reply_text,
        matched_lemma_ids=matched_ids,
        bonus_words=bonus_words
    )


# ---------------------------------------------------------------------------
# Motor de Voz Hibrido - Proxy Unificado POST /api/tts (Etapa E42 / ADR 0033)
# ---------------------------------------------------------------------------

TTS_MAX_CHARS = 1000
_TTS_RATE_BUCKETS: Dict[str, List[float]] = {}
_TTS_RATE_LOCK = threading.Lock()


class TtsProxyRequest(BaseModel):
    provider: str
    text: str
    voiceId: Optional[str] = None
    speed: float = Field(default=1.0)
    stylePrompt: Optional[str] = None
    locale: str = "pt-BR"


def escape_xml_ssml(raw: str) -> str:
    """Escapa caracteres XML criticos para evitar XML Injection em payloads SSML."""
    return (
        raw.replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace('"', "&quot;")
        .replace("'", "&apos;")
    )


def wrap_pcm16_wav(pcm_bytes: bytes, sample_rate: int = 24000, channels: int = 1) -> bytes:
    """Empacota PCM linear 16-bit little-endian em cabecalho WAV RIFF reproduzivel no Android."""
    bits_per_sample = 16
    byte_rate = sample_rate * channels * (bits_per_sample // 8)
    block_align = channels * (bits_per_sample // 8)
    data_size = len(pcm_bytes)
    riff_size = 36 + data_size
    header = struct.pack(
        "<4sI4s4sIHHIIHH4sI",
        b"RIFF",
        riff_size,
        b"WAVE",
        b"fmt ",
        16,
        1,
        channels,
        sample_rate,
        byte_rate,
        block_align,
        bits_per_sample,
        b"data",
        data_size,
    )
    return header + pcm_bytes


def validate_tts_request(req: TtsProxyRequest) -> Tuple[str, str, float, str]:
    clean_provider = (req.provider or "").strip().lower()
    if clean_provider not in ("google_cloud", "azure", "gemini", "piper"):
        raise HTTPException(status_code=400, detail=f"Provedor TTS invalido: {req.provider}")

    clean_text = (req.text or "").strip()
    if not clean_text:
        raise HTTPException(status_code=400, detail="Texto TTS vazio.")
    if len(clean_text) > TTS_MAX_CHARS:
        raise HTTPException(
            status_code=400,
            detail=f"Texto excede o limite rigido de {TTS_MAX_CHARS} caracteres.",
        )

    speed = float(req.speed)
    if not math.isfinite(speed) or speed < 0.8 or speed > 1.5:
        raise HTTPException(status_code=400, detail="Parametro speed deve estar entre 0.8 e 1.5.")

    clean_locale = (req.locale or "pt-BR").strip() or "pt-BR"
    return clean_provider, clean_text, speed, clean_locale


def _enforce_tts_rate_limit(client_key: str) -> None:
    max_per_min = int(os.getenv("LEXICAGE_TTS_RATE_LIMIT_PER_MIN", "60"))
    now = time.monotonic()
    with _TTS_RATE_LOCK:
        bucket = [t for t in _TTS_RATE_BUCKETS.get(client_key, []) if now - t < 60.0]
        if len(bucket) >= max_per_min:
            raise HTTPException(status_code=429, detail="Limite de requisicoes TTS por minuto atingido.")
        bucket.append(now)
        _TTS_RATE_BUCKETS[client_key] = bucket


def _verify_tts_auth(authorization: Optional[str]) -> str:
    """S8: /api/tts segue a mesma politica de /api/*: token obrigatorio, exceto LEXICAGE_DEV_MODE=1.

    Aceita LEXICAGE_TTS_API_TOKEN (token dedicado ao proxy de voz) ou, na sua ausencia, LEXICAGE_API_TOKEN.
    Sem nenhum token configurado e fora do modo dev, o endpoint responde 503 em vez de servir anonimamente
    (o proxy chama APIs pagas de TTS com as credenciais do servidor).
    """
    required_token = (
        os.getenv("LEXICAGE_TTS_API_TOKEN", "").strip()
        or os.getenv("LEXICAGE_API_TOKEN", "").strip()
    )
    provided = _extract_bearer_token(authorization)
    if not required_token:
        dev_mode = os.getenv("LEXICAGE_DEV_MODE", "").strip().lower() in {"1", "true", "yes"}
        if dev_mode:
            return (provided or "anon")[:16]
        raise HTTPException(
            status_code=503,
            detail="LEXICAGE_TTS_API_TOKEN nao configurado (defina LEXICAGE_DEV_MODE=1 apenas em desenvolvimento local)."
        )
    if not provided or not hmac.compare_digest(provided, required_token):
        raise HTTPException(status_code=401, detail="Token de sessao invalido ou ausente.")
    return provided[:16]


def synthesize_google_cloud(req: TtsProxyRequest) -> Tuple[bytes, str]:
    _, clean_text, speed, clean_locale = validate_tts_request(req)
    token = os.getenv("GOOGLE_CLOUD_TTS_TOKEN", "").strip()
    if not token:
        raise HTTPException(status_code=503, detail="GOOGLE_CLOUD_TTS_TOKEN nao configurado no servidor.")

    voice_name = (req.voiceId or "pt-BR-Chirp3-HD-Achernar").strip()
    is_chirp3 = "Chirp3-HD" in voice_name or "chirp3-hd" in voice_name.lower()
    lang_code = "-".join(voice_name.split("-")[:2]) if "-" in voice_name else clean_locale

    audio_config: Dict[str, Any] = {"audioEncoding": "OGG_OPUS"}
    if not is_chirp3:
        audio_config["speakingRate"] = speed

    payload = {
        "input": {"text": clean_text},
        "voice": {"languageCode": lang_code, "name": voice_name},
        "audioConfig": audio_config,
    }
    http_req = urllib.request.Request(
        "https://texttospeech.googleapis.com/v1/text:synthesize",
        data=json.dumps(payload).encode("utf-8"),
        headers={
            "Authorization": f"Bearer {token}",
            "Content-Type": "application/json; charset=utf-8",
        },
        method="POST",
    )
    try:
        with urllib.request.urlopen(http_req, timeout=4.5) as resp:
            body = json.loads(resp.read().decode("utf-8"))
    except urllib.error.HTTPError as exc:
        raise HTTPException(status_code=exc.code, detail=f"Google Cloud TTS erro HTTP {exc.code}")
    except Exception as exc:
        raise HTTPException(status_code=502, detail=f"Falha ao contatar Google Cloud TTS: {exc}")

    audio_b64 = body.get("audioContent")
    if not audio_b64:
        raise HTTPException(status_code=502, detail="Resposta Google Cloud TTS sem audioContent.")
    return base64.b64decode(audio_b64), "audio/ogg"


def synthesize_azure(req: TtsProxyRequest) -> Tuple[bytes, str]:
    _, clean_text, speed, clean_locale = validate_tts_request(req)
    azure_key = os.getenv("AZURE_SPEECH_KEY", "").strip()
    azure_region = os.getenv("AZURE_SPEECH_REGION", "brazilsouth").strip() or "brazilsouth"
    if not azure_key:
        raise HTTPException(status_code=503, detail="AZURE_SPEECH_KEY nao configurada no servidor.")

    voice_name = (req.voiceId or "pt-BR-FranciscaNeural").strip()
    rate_pct = int(round((speed - 1.0) * 100))
    rate_str = f"+{rate_pct}%" if rate_pct >= 0 else f"{rate_pct}%"
    safe_text = escape_xml_ssml(clean_text)
    safe_voice = escape_xml_ssml(voice_name)
    safe_locale = escape_xml_ssml(clean_locale)
    ssml = (
        f'<speak version="1.0" xmlns="http://www.w3.org/2001/10/synthesis" xml:lang="{safe_locale}">'
        f'<voice name="{safe_voice}"><prosody rate="{rate_str}">{safe_text}</prosody></voice>'
        "</speak>"
    )
    url = f"https://{azure_region}.tts.speech.azure.com/cognitiveservices/v1"
    http_req = urllib.request.Request(
        url,
        data=ssml.encode("utf-8"),
        headers={
            "Ocp-Apim-Subscription-Key": azure_key,
            "Content-Type": "application/ssml+xml",
            "X-Microsoft-OutputFormat": "audio-24khz-48kbitrate-mono-mp3",
            "User-Agent": "LexiCageAndroidTTS",
        },
        method="POST",
    )
    try:
        with urllib.request.urlopen(http_req, timeout=4.5) as resp:
            return resp.read(), "audio/mpeg"
    except urllib.error.HTTPError as exc:
        raise HTTPException(status_code=exc.code, detail=f"Azure Speech erro HTTP {exc.code}")
    except Exception as exc:
        raise HTTPException(status_code=502, detail=f"Falha ao contatar Azure Speech: {exc}")


def synthesize_gemini(req: TtsProxyRequest) -> Tuple[bytes, str]:
    _, clean_text, _, clean_locale = validate_tts_request(req)
    api_key = os.getenv("GEMINI_API_KEY", "").strip()
    if not api_key:
        raise HTTPException(status_code=503, detail="GEMINI_API_KEY nao configurada no servidor.")

    voice_name = (req.voiceId or "Kore").strip()
    style = (req.stylePrompt or "").strip()
    prompt_text = f"{style}: {clean_text}" if style else f"Read naturally in {clean_locale}: {clean_text}"

    payload = {
        "contents": [{"parts": [{"text": prompt_text}]}],
        "generationConfig": {
            "responseModalities": ["AUDIO"],
            "speechConfig": {
                "voiceConfig": {
                    "prebuiltVoiceConfig": {
                        "voiceName": voice_name,
                    }
                }
            },
        },
    }
    url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash-preview-tts:generateContent"
    http_req = urllib.request.Request(
        url,
        data=json.dumps(payload).encode("utf-8"),
        headers={
            "x-goog-api-key": api_key,
            "Content-Type": "application/json; charset=utf-8",
        },
        method="POST",
    )
    try:
        with urllib.request.urlopen(http_req, timeout=4.5) as resp:
            body = json.loads(resp.read().decode("utf-8"))
    except urllib.error.HTTPError as exc:
        raise HTTPException(status_code=exc.code, detail=f"Gemini TTS erro HTTP {exc.code}")
    except Exception as exc:
        raise HTTPException(status_code=502, detail=f"Falha ao contatar Gemini TTS: {exc}")

    candidates = body.get("candidates") or []
    first_candidate = candidates[0] if candidates and isinstance(candidates[0], dict) else {}
    parts = (first_candidate.get("content") or {}).get("parts") or []
    first_part = parts[0] if parts and isinstance(parts[0], dict) else {}
    inline = first_part.get("inlineData") or {}
    b64_data = inline.get("data")
    mime_type = inline.get("mimeType", "audio/ogg")
    if not b64_data:
        raise HTTPException(status_code=502, detail="Resposta Gemini TTS sem inlineData.")

    raw_bytes = base64.b64decode(b64_data)
    if "l16" in mime_type.lower() or "pcm" in mime_type.lower():
        rate_match = re.search(r"rate=(\d+)", mime_type)
        rate = int(rate_match.group(1)) if rate_match else 24000
        return wrap_pcm16_wav(raw_bytes, sample_rate=rate), "audio/wav"
    return raw_bytes, mime_type.split(";")[0].strip()


PIPER_DEFAULT_VOICES: Dict[str, str] = {
    "pt-BR": "pt_BR-faber-medium",
    "pt": "pt_BR-faber-medium",
    "it-IT": "it_IT-paola-medium",
    "it": "it_IT-paola-medium",
    "en-US": "en_US-lessac-medium",
    "en": "en_US-lessac-medium",
    "es-ES": "es_ES-davefx-medium",
    "es": "es_ES-davefx-medium",
    "fr-FR": "fr_FR-siwis-medium",
    "fr": "fr_FR-siwis-medium",
    "de-DE": "de_DE-thorsten-medium",
    "de": "de_DE-thorsten-medium",
}
_PIPER_VOICE_NAME_RE = re.compile(r"^[A-Za-z0-9_.-]+$")


def resolve_piper_voice_path(voice_id: Optional[str], locale: str) -> Path:
    voices_dir = Path(os.getenv("LEXICAGE_PIPER_VOICES_DIR", "/var/lib/lexicage/voices")).resolve()
    raw_voice = (voice_id or "").strip()
    if not raw_voice:
        norm_locale = (locale or "pt-BR").strip()
        raw_voice = (
            PIPER_DEFAULT_VOICES.get(norm_locale)
            or PIPER_DEFAULT_VOICES.get(norm_locale.split("-")[0])
            or "pt_BR-faber-medium"
        )
    if (
        not _PIPER_VOICE_NAME_RE.fullmatch(raw_voice)
        or ".." in raw_voice
        or raw_voice.startswith(".")
    ):
        raise HTTPException(status_code=400, detail="Identificador de voz Piper invalido.")

    filename = raw_voice if raw_voice.endswith(".onnx") else f"{raw_voice}.onnx"
    resolved = (voices_dir / filename).resolve()
    if not resolved.is_relative_to(voices_dir):
        raise HTTPException(status_code=400, detail="Caminho de voz Piper invalido.")
    if not resolved.is_file():
        raise HTTPException(
            status_code=503,
            detail=f"Modelo de voz Piper nao encontrado: {filename}",
        )
    return resolved


def _read_piper_sample_rate(model_path: Path) -> int:
    config_path = Path(f"{model_path}.json")
    if config_path.is_file():
        try:
            payload = json.loads(config_path.read_text(encoding="utf-8"))
            rate = int(payload.get("audio", {}).get("sample_rate", 22050))
            if rate > 0:
                return rate
        except (OSError, ValueError, TypeError, json.JSONDecodeError):
            pass
    return 22050


def synthesize_piper(req: TtsProxyRequest) -> Tuple[bytes, str]:
    _, text, speed, locale = validate_tts_request(req)
    model_path = resolve_piper_voice_path(req.voiceId, locale)
    piper_bin = os.getenv("LEXICAGE_PIPER_BIN", "piper").strip() or "piper"
    if not (Path(piper_bin).is_file() or shutil.which(piper_bin)):
        raise HTTPException(status_code=503, detail="Binario Piper TTS nao instalado no servidor.")

    length_scale = max(0.25, min(4.0, 1.0 / speed))
    try:
        with _PIPER_SEMAPHORE:
            proc = subprocess.run(
                [
                    piper_bin,
                    "--model",
                    str(model_path),
                    "--output-raw",
                    "--length_scale",
                    f"{length_scale:.3f}",
                ],
                input=text.encode("utf-8"),
                capture_output=True,
                timeout=45,
                check=False,
                shell=False,
            )
    except FileNotFoundError as exc:
        raise HTTPException(status_code=503, detail=f"Binario Piper indisponivel: {exc}")
    except subprocess.TimeoutExpired:
        raise HTTPException(status_code=504, detail="Tempo limite excedido ao sintetizar com Piper.")

    if proc.returncode != 0 or not proc.stdout:
        stderr_snippet = (proc.stderr or b"").decode("utf-8", errors="ignore")[:240]
        raise HTTPException(
            status_code=502,
            detail=f"Falha no Piper TTS (exit={proc.returncode}): {stderr_snippet or 'audio vazio'}",
        )

    sample_rate = _read_piper_sample_rate(model_path)
    return wrap_pcm16_wav(proc.stdout, sample_rate=sample_rate, channels=1), "audio/wav"


_PIPER_SEMAPHORE = threading.Semaphore(max(1, int(os.getenv("LEXICAGE_PIPER_MAX_CONCURRENCY", "2"))))


@app.post("/api/tts")
def proxy_tts(
    req: TtsProxyRequest,
    request: Request,
    authorization: Optional[str] = Header(default=None),
):
    client_host = request.client.host if request.client else "local"
    token_key = _verify_tts_auth(authorization)
    _enforce_tts_rate_limit(f"{client_host}:{token_key}")

    provider, _, _, _ = validate_tts_request(req)
    if provider == "google_cloud":
        audio_bytes, media_type = synthesize_google_cloud(req)
    elif provider == "azure":
        audio_bytes, media_type = synthesize_azure(req)
    elif provider == "piper":
        audio_bytes, media_type = synthesize_piper(req)
    else:
        audio_bytes, media_type = synthesize_gemini(req)

    return Response(
        content=audio_bytes,
        media_type=media_type,
        headers={"X-TTS-Provider": provider},
    )


if __name__ == "__main__":
    import uvicorn
    host = os.getenv("LEXICAGE_HOST", "127.0.0.1")
    port = int(os.getenv("LEXICAGE_PORT", "8000"))
    # S8: auto-reload so em desenvolvimento (LEXICAGE_DEV_MODE=1); em producao o systemd gerencia o processo.
    dev_reload = os.getenv("LEXICAGE_DEV_MODE", "").strip().lower() in {"1", "true", "yes"}
    uvicorn.run("server:app", host=host, port=port, reload=dev_reload)
