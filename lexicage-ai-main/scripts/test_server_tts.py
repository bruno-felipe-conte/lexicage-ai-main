import base64
import json
import os
import struct
import unittest
from unittest.mock import patch

import sys
import types
from pathlib import Path

ROOT_DIR = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT_DIR))

try:
    import fastapi  # noqa: F401
    import pydantic  # noqa: F401
except ImportError:
    fastapi_mod = types.ModuleType("fastapi")
    cors_mod = types.ModuleType("fastapi.middleware.cors")
    mw_mod = types.ModuleType("fastapi.middleware")
    pydantic_mod = types.ModuleType("pydantic")

    class HTTPException(Exception):
        def __init__(self, status_code: int, detail: str = ""):
            super().__init__(detail)
            self.status_code = status_code
            self.detail = detail

    class _DummyApp:
        def add_middleware(self, *args, **kwargs):
            pass

        def get(self, *args, **kwargs):
            return lambda fn: fn

        def post(self, *args, **kwargs):
            return lambda fn: fn

    class _BaseModel:
        def __init__(self, **kwargs):
            for k, v in self.__class__.__annotations__.items():
                if hasattr(self.__class__, k):
                    setattr(self, k, getattr(self.__class__, k))
            for k, v in kwargs.items():
                setattr(self, k, v)

    fastapi_mod.FastAPI = lambda *a, **kw: _DummyApp()
    fastapi_mod.File = lambda *a, **kw: None
    fastapi_mod.UploadFile = object
    fastapi_mod.HTTPException = HTTPException
    fastapi_mod.Header = lambda *a, **kw: None
    fastapi_mod.Request = object
    fastapi_mod.Response = lambda content=b"", media_type="", headers=None: (content, media_type, headers)
    cors_mod.CORSMiddleware = object
    pydantic_mod.BaseModel = _BaseModel
    pydantic_mod.Field = lambda default=None, **kw: default
    sys.modules["fastapi"] = fastapi_mod
    sys.modules["fastapi.middleware"] = mw_mod
    sys.modules["fastapi.middleware.cors"] = cors_mod
    sys.modules["pydantic"] = pydantic_mod

import server  # noqa: E402
from fastapi import HTTPException  # noqa: E402


class _FakeHttpResponse:
    def __init__(self, body: bytes):
        self._body = body

    def read(self) -> bytes:
        return self._body

    def __enter__(self):
        return self

    def __exit__(self, exc_type, exc, tb):
        return False


class TtsProxyTests(unittest.TestCase):
    def setUp(self):
        server._TTS_RATE_BUCKETS.clear()

    def test_escape_xml_ssml_escapes_all_special_chars(self):
        raw = """Ciao & <script>"test"</script> 'ok'"""
        escaped = server.escape_xml_ssml(raw)
        self.assertEqual(
            escaped,
            "Ciao &amp; &lt;script&gt;&quot;test&quot;&lt;/script&gt; &apos;ok&apos;",
        )

    def test_wrap_pcm16_wav_header_valid(self):
        pcm = b"\x01\x02\x03\x04"
        wav = server.wrap_pcm16_wav(pcm, sample_rate=24000, channels=1)
        self.assertTrue(wav.startswith(b"RIFF"))
        self.assertEqual(wav[8:12], b"WAVE")
        self.assertEqual(len(wav), 44 + len(pcm))
        sample_rate = struct.unpack("<I", wav[24:28])[0]
        self.assertEqual(sample_rate, 24000)

    def test_rejects_empty_and_over_1000_chars(self):
        with self.assertRaises(HTTPException) as ctx_empty:
            server.validate_tts_request(
                server.TtsProxyRequest(provider="google_cloud", text="   ", voiceId="pt-BR-Chirp3-HD-Achernar")
            )
        self.assertEqual(ctx_empty.exception.status_code, 400)

        with self.assertRaises(HTTPException) as ctx_long:
            server.validate_tts_request(
                server.TtsProxyRequest(provider="google_cloud", text="a" * 1001, voiceId="pt-BR-Chirp3-HD-Achernar")
            )
        self.assertEqual(ctx_long.exception.status_code, 400)

    def test_google_cloud_chirp3_hd_omits_speaking_rate_and_ssml(self):
        captured = {}

        def fake_urlopen(req, timeout=10):
            captured["url"] = req.full_url
            captured["headers"] = dict(req.header_items())
            captured["payload"] = json.loads(req.data.decode("utf-8"))
            audio_b64 = base64.b64encode(b"OggS-fake-chirp").decode("ascii")
            return _FakeHttpResponse(json.dumps({"audioContent": audio_b64}).encode("utf-8"))

        with patch.dict(os.environ, {"GOOGLE_CLOUD_TTS_TOKEN": "test-gc-token"}, clear=False):
            with patch("urllib.request.urlopen", side_effect=fake_urlopen):
                req = server.TtsProxyRequest(
                    provider="google_cloud",
                    text="Olá mundo!",
                    voiceId="pt-BR-Chirp3-HD-Achernar",
                    speed=1.35,
                    locale="pt-BR",
                )
                audio, mime = server.synthesize_google_cloud(req)

        self.assertEqual(audio, b"OggS-fake-chirp")
        self.assertEqual(mime, "audio/ogg")
        self.assertIn("text", captured["payload"]["input"])
        self.assertNotIn("ssml", captured["payload"]["input"])
        self.assertNotIn("speakingRate", captured["payload"]["audioConfig"])
        self.assertNotIn("pitch", captured["payload"]["audioConfig"])

    def test_google_cloud_neural2_includes_speaking_rate(self):
        captured = {}

        def fake_urlopen(req, timeout=10):
            captured["payload"] = json.loads(req.data.decode("utf-8"))
            audio_b64 = base64.b64encode(b"OggS-fake-neural2").decode("ascii")
            return _FakeHttpResponse(json.dumps({"audioContent": audio_b64}).encode("utf-8"))

        with patch.dict(os.environ, {"GOOGLE_CLOUD_TTS_TOKEN": "test-gc-token"}, clear=False):
            with patch("urllib.request.urlopen", side_effect=fake_urlopen):
                req = server.TtsProxyRequest(
                    provider="google_cloud",
                    text="Olá Neural2!",
                    voiceId="pt-BR-Neural2-A",
                    speed=1.2,
                    locale="pt-BR",
                )
                audio, mime = server.synthesize_google_cloud(req)

        self.assertEqual(audio, b"OggS-fake-neural2")
        self.assertEqual(mime, "audio/ogg")
        self.assertAlmostEqual(captured["payload"]["audioConfig"]["speakingRate"], 1.2)

    def test_azure_escapes_xml_injection_and_returns_mp3(self):
        captured = {}

        def fake_urlopen(req, timeout=10):
            captured["url"] = req.full_url
            captured["headers"] = {k.lower(): v for k, v in req.header_items()}
            captured["body"] = req.data.decode("utf-8")
            return _FakeHttpResponse(b"ID3-fake-mp3")

        with patch.dict(
            os.environ,
            {"AZURE_SPEECH_KEY": "az-secret", "AZURE_SPEECH_REGION": "brazilsouth"},
            clear=False,
        ):
            with patch("urllib.request.urlopen", side_effect=fake_urlopen):
                req = server.TtsProxyRequest(
                    provider="azure",
                    text='Use "A & B" <br/> fast',
                    voiceId="pt-BR-FranciscaNeural",
                    speed=1.10,
                    locale="pt-BR",
                )
                audio, mime = server.synthesize_azure(req)

        self.assertEqual(audio, b"ID3-fake-mp3")
        self.assertEqual(mime, "audio/mpeg")
        self.assertEqual(
            captured["url"],
            "https://brazilsouth.tts.speech.azure.com/cognitiveservices/v1",
        )
        self.assertEqual(captured["headers"]["ocp-apim-subscription-key"], "az-secret")
        self.assertIn("&quot;A &amp; B&quot; &lt;br/&gt; fast", captured["body"])
        self.assertIn("rate=\"+10%\"", captured["body"])

    def test_gemini_native_tts_wraps_l16_pcm_to_wav(self):
        captured = {}
        raw_pcm = b"\x10\x00\x20\x00"

        def fake_urlopen(req, timeout=10):
            captured["url"] = req.full_url
            captured["headers"] = {k.lower(): v for k, v in req.header_items()}
            captured["payload"] = json.loads(req.data.decode("utf-8"))
            resp = {
                "candidates": [
                    {
                        "content": {
                            "parts": [
                                {
                                    "inlineData": {
                                        "mimeType": "audio/L16;rate=24000",
                                        "data": base64.b64encode(raw_pcm).decode("ascii"),
                                    }
                                }
                            ]
                        }
                    }
                ]
            }
            return _FakeHttpResponse(json.dumps(resp).encode("utf-8"))

        with patch.dict(os.environ, {"GEMINI_API_KEY": "gem-secret"}, clear=False):
            with patch("urllib.request.urlopen", side_effect=fake_urlopen):
                req = server.TtsProxyRequest(
                    provider="gemini",
                    text="Ciao amico!",
                    voiceId="Kore",
                    speed=1.0,
                    stylePrompt="Fale de forma clara e amigavel",
                    locale="it-IT",
                )
                audio, mime = server.synthesize_gemini(req)

        self.assertEqual(mime, "audio/wav")
        self.assertTrue(audio.startswith(b"RIFF"))
        self.assertIn(b"\x10\x00\x20\x00", audio)
        self.assertEqual(captured["headers"]["x-goog-api-key"], "gem-secret")
        self.assertEqual(
            captured["payload"]["generationConfig"]["speechConfig"]["voiceConfig"]["prebuiltVoiceConfig"]["voiceName"],
            "Kore",
        )


class OracleKitTests(unittest.TestCase):
    def setUp(self):
        import tempfile
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.voices = Path(self.tmp.name) / "voices"
        self.voices.mkdir()
        (self.voices / "pt_BR-faber-medium.onnx").write_bytes(b"x")
        (self.voices / "pt_BR-faber-medium.onnx.json").write_text(
            json.dumps({"audio": {"sample_rate": 16000}})
        )
        server._TTS_RATE_BUCKETS.clear()

    def test_resolve_piper_voice_rejects_traversal(self):
        with patch.dict(os.environ, {"LEXICAGE_PIPER_VOICES_DIR": str(self.voices)}):
            for bad in ("../etc/passwd", "a/b", "..", ".hidden", "x y"):
                with self.assertRaises(server.HTTPException) as ctx:
                    server.resolve_piper_voice_path(bad, "pt-BR")
                self.assertEqual(ctx.exception.status_code, 400)

    def test_resolve_piper_voice_missing_is_503(self):
        with patch.dict(os.environ, {"LEXICAGE_PIPER_VOICES_DIR": str(self.voices)}):
            with self.assertRaises(server.HTTPException) as ctx:
                server.resolve_piper_voice_path("nao_existe", "pt-BR")
            self.assertEqual(ctx.exception.status_code, 503)

    def test_resolve_piper_default_voice_by_locale(self):
        with patch.dict(os.environ, {"LEXICAGE_PIPER_VOICES_DIR": str(self.voices)}):
            path = server.resolve_piper_voice_path(None, "pt-BR")
            self.assertEqual(path.name, "pt_BR-faber-medium.onnx")

    def test_synthesize_piper_wraps_wav_with_model_sample_rate(self):
        class _Proc:
            returncode = 0
            stdout = b"\x01\x00" * 10
            stderr = b""

        req = server.TtsProxyRequest(provider="piper", text="Ola", speed=1.0, locale="pt-BR")
        env = {"LEXICAGE_PIPER_VOICES_DIR": str(self.voices), "LEXICAGE_PIPER_BIN": sys.executable}
        with patch.dict(os.environ, env), patch.object(
            server.subprocess, "run", return_value=_Proc()
        ) as run:
            audio, media = server.synthesize_piper(req)
        self.assertEqual(media, "audio/wav")
        self.assertEqual(audio[:4], b"RIFF")
        self.assertEqual(struct.unpack("<I", audio[24:28])[0], 16000)
        self.assertFalse(run.call_args.kwargs.get("shell", False))

    def test_api_auth_enforced_only_with_token(self):
        with patch.dict(os.environ, {"LEXICAGE_API_TOKEN": ""}):
            server._verify_api_auth(None)
        with patch.dict(os.environ, {"LEXICAGE_API_TOKEN": "segredo"}):
            server._verify_api_auth("Bearer segredo")
            for bad in (None, "Bearer errado"):
                with self.assertRaises(server.HTTPException) as ctx:
                    server._verify_api_auth(bad)
                self.assertEqual(ctx.exception.status_code, 401)

    def test_tts_auth_uses_constant_time_compare(self):
        with patch.dict(os.environ, {"LEXICAGE_TTS_API_TOKEN": "tok"}):
            self.assertEqual(server._verify_tts_auth("Bearer tok"), "tok")
            with self.assertRaises(server.HTTPException):
                server._verify_tts_auth("Bearer outro")

    def test_sync_assets_catalog_builds_and_ignores_partials(self):
        sys.path.insert(0, str(ROOT_DIR / "deploy" / "oracle"))
        import sync_assets_catalog as sac

        assets = Path(self.tmp.name) / "assets"
        (assets / "gguf").mkdir(parents=True)
        (assets / "gguf" / "m.gguf").write_bytes(b"abc")
        (assets / "gguf" / "m2.gguf.part").write_bytes(b"zzz")
        (assets / "gguf" / ".hidden.gguf").write_bytes(b"zzz")
        catalog = sac.build_catalog(assets)
        sac.write_catalog(assets, catalog)
        self.assertEqual([e["name"] for e in catalog["gguf"]], ["m.gguf"])
        self.assertEqual(catalog["gguf"][0]["sizeBytes"], 3)
        self.assertEqual(len(catalog["gguf"][0]["sha256"]), 64)
        self.assertTrue((assets / "catalog.json").is_file())
        self.assertFalse((assets / "catalog.json.tmp").exists())

    def test_proxy_tts_is_sync_threadpool_with_piper_semaphore(self):
        import inspect
        import threading

        self.assertFalse(
            inspect.iscoroutinefunction(server.proxy_tts),
            "proxy_tts deve ser sincrona para nao bloquear o event loop do FastAPI/uvicorn",
        )
        self.assertTrue(hasattr(server, "_PIPER_SEMAPHORE"))
        self.assertIsInstance(server._PIPER_SEMAPHORE, threading.Semaphore)

    def test_validate_tts_rejects_nan_and_inf_speed(self):
        for bad_speed in (float("nan"), float("inf"), float("-inf")):
            req = server.TtsProxyRequest(provider="piper", text="Ola", speed=bad_speed, locale="pt-BR")
            with self.assertRaises(server.HTTPException) as ctx:
                server.validate_tts_request(req)
            self.assertEqual(ctx.exception.status_code, 400)

    def test_synthesize_gemini_empty_candidates_raises_502(self):
        class _EmptyResp:
            def __enter__(self):
                return self
            def __exit__(self, *args):
                return False
            def read(self):
                return json.dumps({"candidates": []}).encode("utf-8")

        req = server.TtsProxyRequest(provider="gemini", text="Ola", voiceId="Kore", speed=1.0, locale="pt-BR")
        with patch.dict(os.environ, {"GEMINI_API_KEY": "gem-secret"}), patch.object(
            server.urllib.request, "urlopen", return_value=_EmptyResp()
        ):
            with self.assertRaises(server.HTTPException) as ctx:
                server.synthesize_gemini(req)
            self.assertEqual(ctx.exception.status_code, 502)


if __name__ == "__main__":
    unittest.main()
